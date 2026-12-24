package nl.robbertvdzon.hkh.zoek.analysis.impl

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisOutcome
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisUsage
import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.analysis.ExtractedFact
import nl.robbertvdzon.hkh.zoek.analysis.RejectedFact
import nl.robbertvdzon.hkh.zoek.analysis.TopicSummary

// Zet een AnalysisOutcome om naar JSON en terug. Met de hand, zodat er geen extra bibliotheek voor Kotlin-klassen nodig is.
internal class AnalysisJson {
    private val mapper = ObjectMapper()

    fun toJson(outcome: AnalysisOutcome): String {
        val root = mapper.createObjectNode()
        root.put("documentId", outcome.documentId)
        outcome.analysis?.let { analysis ->
            val node = root.putObject("analysis")
            node.put("summary", analysis.summary)
            analysis.topics.forEach { node.withArray("topics").addObject().put("topic", it.topic).put("summary", it.summary) }
            if (analysis.topics.isEmpty()) node.putArray("topics")
            val facts = node.putArray("facts")
            analysis.facts.forEach { writeFact(facts.addObject(), it) }
        }
        val rejected = root.putArray("rejectedFacts")
        outcome.rejectedFacts.forEach { writeFact(rejected.addObject().also { o -> o.put("reason", it.reason) }.putObject("fact"), it.fact) }
        val errors = root.putArray("errors")
        outcome.errors.forEach { errors.add(it) }
        val usage = root.putObject("usage")
        usage.put("calls", outcome.usage.calls).put("durationMs", outcome.usage.durationMs)
            .put("inputTokens", outcome.usage.inputTokens).put("outputTokens", outcome.usage.outputTokens)
        outcome.usage.costUsd?.let { usage.put("costUsd", it) } ?: usage.putNull("costUsd")
        val raw = root.putArray("rawTexts")
        outcome.rawTexts.forEach { raw.add(it) }
        return mapper.writeValueAsString(root)
    }

    fun fromJson(text: String): AnalysisOutcome {
        val root = mapper.readTree(text)
        val analysis = root.path("analysis").takeIf { it.isObject }?.let { node ->
            DocumentAnalysis(
                summary = node.path("summary").asText(),
                topics = node.path("topics").map { TopicSummary(it.path("topic").asText(), it.path("summary").asText()) },
                facts = node.path("facts").map { readFact(it) },
            )
        }
        val usage = root.path("usage")
        return AnalysisOutcome(
            documentId = root.path("documentId").asText(),
            analysis = analysis,
            rejectedFacts = root.path("rejectedFacts").map { RejectedFact(readFact(it.path("fact")), it.path("reason").asText()) },
            errors = root.path("errors").map { it.asText() },
            usage = AnalysisUsage(
                calls = usage.path("calls").asInt(),
                durationMs = usage.path("durationMs").asDouble(),
                inputTokens = usage.path("inputTokens").asInt(),
                outputTokens = usage.path("outputTokens").asInt(),
                costUsd = usage.path("costUsd").takeIf { it.isNumber }?.asDouble(),
            ),
            rawTexts = root.path("rawTexts").map { it.asText() },
        )
    }

    private fun writeFact(node: ObjectNode, fact: ExtractedFact) {
        node.put("subject", fact.subject).put("relation", fact.relation).put("objectValue", fact.objectValue)
        fact.year?.let { node.put("year", it) } ?: node.putNull("year")
        node.put("certainty", fact.certainty).put("evidence", fact.evidence)
    }

    private fun readFact(node: JsonNode) = ExtractedFact(
        subject = node.path("subject").asText(),
        relation = node.path("relation").asText(),
        objectValue = node.path("objectValue").asText(),
        year = node.path("year").takeIf { it.isInt }?.asInt(),
        certainty = node.path("certainty").asText(),
        evidence = node.path("evidence").asText(),
    )
}
