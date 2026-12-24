package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisOutcome
import nl.robbertvdzon.hkh.zoek.analysis.impl.AnalysisSummaryService
import nl.robbertvdzon.hkh.zoek.analysis.impl.LlmDocumentAnalysisService
import nl.robbertvdzon.hkh.zoek.analysis.impl.PostgresAnalysisStore
import nl.robbertvdzon.hkh.zoek.analysis.impl.StoredDocumentAnalysisService
import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.llm.apiKeyAvailable
import nl.robbertvdzon.hkh.zoek.llm.impl.PROVIDER_OLLAMA
import nl.robbertvdzon.hkh.zoek.llm.impl.createLlmClient
import nl.robbertvdzon.hkh.zoek.testset.impl.FICTIONAL_CATEGORY
import nl.robbertvdzon.hkh.zoek.testset.impl.FileProefsetLoader

private const val ARCHIVE_SIZE = 19_985

// R7p stap 4: laat modelvarianten dezelfde artikelen analyseren en vergelijkt geldigheid, snelheid en kosten.
// Instellingen via omgevingsvariabelen:
//   ZOEK_ANALYSE_VARIANTEN  bijvoorbeeld "A,B" (standaard alle vier)
//   ZOEK_ANALYSE_AANTAL     artikelen per model: een getal (verdeeld over de soorten, standaard 20) of "alle"
//   ZOEK_ANALYSE_MODUS      COMBINED (één aanroep, standaard) of SEPARATE (drie aanroepen)
//   ZOEK_ANALYSE_TOON       "ja" toont per artikel de samenvatting, onderwerpen en feiten
// LET OP: varianten met aanbieder openrouter sturen de brontekst naar OpenRouter (zie README). De fictieve bronnen F1–F4 zijn onschuldig.
fun main() {
    val settings = loadAnalysisSettings()
    val wantedIds = (System.getenv("ZOEK_ANALYSE_VARIANTEN") ?: settings.variants.joinToString(",") { it.id }).split(',').map { it.trim() }
    val mode = AnalysisMode.valueOf(System.getenv("ZOEK_ANALYSE_MODUS") ?: "COMBINED")
    val show = System.getenv("ZOEK_ANALYSE_TOON") == "ja"
    val entries = FileProefsetLoader(loadArchiveSettings(), settings).load()
    val count = System.getenv("ZOEK_ANALYSE_AANTAL")?.takeIf { it != "alle" }?.toInt() ?: if (System.getenv("ZOEK_ANALYSE_AANTAL") == "alle") entries.size else 20
    val chosen = pickSpread(entries.map { it.category to it.document }, count)
    println("Proefset: ${entries.size} artikelen; per model $count: ${chosen.groupingBy { it.first }.eachCount()}; modus $mode; promptversie ${settings.promptVersion}\n")

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val store = PostgresAnalysisStore(database, settings.schema)
        val summaryService = AnalysisSummaryService()
        val summaries = wantedIds.mapNotNull { id ->
            val variant = settings.variant(id)
            if (variant.provider != PROVIDER_OLLAMA && !apiKeyAvailable()) {
                println("Variant $id (${variant.model}) overgeslagen: geen OpenRouter-sleutel in de omgeving.\n")
                return@mapNotNull null
            }
            val service = StoredDocumentAnalysisService(
                LlmDocumentAnalysisService(createLlmClient(variant.provider, variant.model), mode, settings.maxCharacters),
                store, variant.provider, variant.model, settings.promptVersion, mode,
            )
            println("=== Variant $id — ${variant.description} (${variant.provider}: ${variant.model}) ===")
            val outcomes = chosen.map { (category, document) ->
                val outcome = service.analyze(document)
                val shortStatus = if (outcome.usable) "${outcome.analysis!!.facts.size} feiten, ${outcome.rejectedFacts.size} afgekeurd" else "MISLUKT: ${outcome.errors.firstOrNull()}"
                println("  ${document.id.padEnd(22)} ${category.take(22).padEnd(22)} ${if (outcome.reused) "hergebruikt " else "nieuw       "} ${(outcome.usage.durationMs / 1000).toString().take(5)} s  $shortStatus")
                if (show) printAnalysis(outcome)
                outcome
            }
            println()
            summaryService.summarize("$id ${variant.model}", outcomes, variant.provider == PROVIDER_OLLAMA)
        }
        if (summaries.isNotEmpty()) println(summaryService.format(summaries, ARCHIVE_SIZE))
    }
}

// Verdeelt `count` artikelen zo gelijk mogelijk over de soorten, in vaste volgorde.
private fun pickSpread(entries: List<Pair<String, Document>>, count: Int): List<Pair<String, Document>> {
    val groups = entries.groupBy { it.first }.values.map { it.toMutableList() }
    val result = mutableListOf<Pair<String, Document>>()
    while (result.size < count && groups.any { it.isNotEmpty() }) {
        groups.forEach { group -> if (result.size < count && group.isNotEmpty()) result += group.removeAt(0) }
    }
    return result
}

private fun printAnalysis(outcome: AnalysisOutcome) {
    val analysis = outcome.analysis ?: return
    println("      samenvatting: ${analysis.summary}")
    analysis.topics.forEach { println("      onderwerp: ${it.topic} — ${it.summary}") }
    analysis.facts.forEach { println("      feit: ${it.subject} | ${it.relation} | ${it.objectValue} | ${it.year ?: "-"} | ${it.certainty} | \"${it.evidence.take(90)}\"") }
    outcome.rejectedFacts.forEach { println("      AFGEKEURD (${it.reason}): ${it.fact.subject} | ${it.fact.relation} | \"${it.fact.evidence.take(70)}\"") }
}
