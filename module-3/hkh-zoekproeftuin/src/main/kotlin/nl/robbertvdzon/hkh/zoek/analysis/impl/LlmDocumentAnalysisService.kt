package nl.robbertvdzon.hkh.zoek.analysis.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisOutcome
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisUsage
import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysisService
import nl.robbertvdzon.hkh.zoek.llm.LlmClient
import nl.robbertvdzon.hkh.zoek.llm.LlmResponse

// Analyseert een artikel met één LlmClient. Bij COMBINED is dat één aanroep, bij SEPARATE drie (samenvatting, onderwerpen, feiten).
// Een fout van het model of het netwerk breekt de benchmark niet af: het artikel krijgt dan een fout in plaats van een analyse.
class LlmDocumentAnalysisService(
    private val llmClient: LlmClient,
    private val mode: AnalysisMode,
    private val maxCharacters: Int,
) : DocumentAnalysisService {
    private val parser = AnalysisParser()

    override fun analyze(document: Document): AnalysisOutcome {
        val article = document.tekst.take(maxCharacters)
        val responses = mutableListOf<LlmResponse>()
        val errors = mutableListOf<String>()
        var summary: String? = null
        var topics: List<nl.robbertvdzon.hkh.zoek.analysis.TopicSummary>? = null
        var facts: List<nl.robbertvdzon.hkh.zoek.analysis.ExtractedFact>? = null
        val rejected = mutableListOf<nl.robbertvdzon.hkh.zoek.analysis.RejectedFact>()

        AnalysisPrompts.systemPrompts(mode).forEach { system ->
            val response = try {
                llmClient.complete(system, AnalysisPrompts.userPrompt(article))
            } catch (e: Exception) {
                errors += "Modelaanroep mislukt: ${e.message?.take(200)}"
                return@forEach
            }
            responses += response
            val parsed = parser.parse(response.text, article)
            errors += parsed.errors
            parsed.summary?.let { summary = it }
            parsed.topics?.let { topics = it }
            parsed.facts?.let { facts = it }
            rejected += parsed.rejected
        }

        val analysis = if (summary != null && topics != null && facts != null) DocumentAnalysis(summary!!, topics!!, facts!!) else null
        if (analysis == null && errors.isEmpty()) errors += "Een onderdeel (samenvatting, onderwerpen of feiten) ontbreekt in de uitvoer"
        return AnalysisOutcome(document.id, analysis, rejected, errors, usage(responses), responses.map { it.text })
    }

    private fun usage(responses: List<LlmResponse>) = AnalysisUsage(
        calls = responses.size,
        durationMs = responses.sumOf { it.durationMs },
        inputTokens = responses.sumOf { it.inputTokens },
        outputTokens = responses.sumOf { it.outputTokens },
        costUsd = if (responses.isNotEmpty() && responses.all { it.costUsd != null }) responses.sumOf { it.costUsd!! } else null,
    )
}
