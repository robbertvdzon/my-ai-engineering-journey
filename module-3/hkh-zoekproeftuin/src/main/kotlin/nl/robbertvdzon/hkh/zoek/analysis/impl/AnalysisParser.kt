package nl.robbertvdzon.hkh.zoek.analysis.impl

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.analysis.ExtractedFact
import nl.robbertvdzon.hkh.zoek.analysis.RejectedFact
import nl.robbertvdzon.hkh.zoek.analysis.TopicSummary

private val CERTAINTIES = setOf("certain", "approximate", "uncertain")

// Wat uit de uitvoer van het model kwam, met de controle van elk feit.
internal class ParsedAnalysis(
    val summary: String?,
    val topics: List<TopicSummary>?,
    val facts: List<ExtractedFact>?,
    val rejected: List<RejectedFact>,
    val errors: List<String>,
)

// Leest de JSON van het model en controleert elk feit in Kotlin, voordat er een ander model aan te pas komt:
//  - bewijs staat letterlijk in het artikel (witruimte telt niet), subject en relation zijn gevuld;
//  - een jaar staat als getal in het bewijs; certainty is een bekende waarde.
// Een feit dat dit niet haalt, wordt afgekeurd en niet gebruikt.
internal class AnalysisParser {
    private val mapper = ObjectMapper()

    fun parse(modelText: String, articleText: String): ParsedAnalysis {
        val root = try {
            mapper.readTree(stripCodeFence(modelText))
        } catch (e: Exception) {
            return ParsedAnalysis(null, null, null, emptyList(), listOf("Geen geldige JSON: ${e.message?.lineSequence()?.firstOrNull()}"))
        }
        if (root == null || !root.isObject) return ParsedAnalysis(null, null, null, emptyList(), listOf("De JSON is geen object"))

        val errors = mutableListOf<String>()
        val summary = root.path("summary").takeIf { it.isTextual }?.asText()?.trim()
        val topics = root.path("topics").takeIf { it.isArray }?.mapNotNull { node ->
            val topic = node.path("topic").takeIf { it.isTextual }?.asText()?.trim().orEmpty()
            val text = node.path("summary").takeIf { it.isTextual }?.asText()?.trim().orEmpty()
            if (topic.isEmpty() || text.isEmpty()) null else TopicSummary(topic, text)
        }
        val accepted = mutableListOf<ExtractedFact>()
        val rejected = mutableListOf<RejectedFact>()
        val facts = root.path("facts").takeIf { it.isArray }?.let { array ->
            val normalizedArticle = normalize(articleText)
            array.forEach { node -> check(node, normalizedArticle, accepted, rejected) }
            accepted.distinctBy { listOf(it.subject, it.relation, it.objectValue, it.evidence) }
        }
        return ParsedAnalysis(summary, topics, facts, rejected, errors)
    }

    private fun check(node: JsonNode, normalizedArticle: String, accepted: MutableList<ExtractedFact>, rejected: MutableList<RejectedFact>) {
        fun text(name: String) = node.path(name).takeIf { it.isTextual }?.asText()?.trim().orEmpty()
        val year = node.path("year").takeIf { it.isInt || (it.isTextual && it.asText().toIntOrNull() != null) }?.asInt() ?: node.path("year").asText().toIntOrNull()
        val fact = ExtractedFact(text("subject"), text("relation"), text("objectValue"), year, text("certainty").lowercase(), text("evidence"))
        val reason = when {
            fact.subject.isEmpty() || fact.relation.isEmpty() -> "subject of relation ontbreekt"
            fact.evidence.isEmpty() -> "bewijs ontbreekt"
            normalize(fact.evidence) !in normalizedArticle -> "bewijs staat niet letterlijk in het artikel"
            fact.certainty !in CERTAINTIES -> "onbekende certainty '${fact.certainty}'"
            fact.year != null && fact.year.toString() !in fact.evidence -> "jaar ${fact.year} staat niet in het bewijs"
            else -> null
        }
        if (reason == null) accepted += fact else rejected += RejectedFact(fact, reason)
    }

    private fun stripCodeFence(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }

    private fun normalize(text: String) = text.replace(Regex("\\s+"), " ").trim()
}
