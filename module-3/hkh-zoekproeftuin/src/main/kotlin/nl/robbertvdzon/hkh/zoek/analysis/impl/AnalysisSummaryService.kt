package nl.robbertvdzon.hkh.zoek.analysis.impl

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisOutcome
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisSummary
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// Tijd, tokens en kosten tellen alleen artikelen die nu door het model zijn gemaakt: een hergebruikte analyse heeft
// de gemeten waarden van toen, en die zijn hier juist wat we willen weten. Beide worden dus meegenomen.
class AnalysisSummaryService {

    fun summarize(label: String, outcomes: List<AnalysisOutcome>, isLocal: Boolean): AnalysisSummary {
        val costs = outcomes.map { it.usage.costUsd }
        return AnalysisSummary(
            label = label,
            articles = outcomes.size,
            reused = outcomes.count { it.reused },
            usable = outcomes.count { it.usable },
            facts = outcomes.sumOf { it.analysis?.facts?.size ?: 0 },
            rejectedFacts = outcomes.sumOf { it.rejectedFacts.size },
            rejectedByReason = outcomes.flatMap { it.rejectedFacts }.groupingBy { it.reason.substringBefore(" '").replace(Regex("\\d{4}"), "<jaar>") }.eachCount(),
            averageDurationMs = outcomes.map { it.usage.durationMs }.average(),
            averageInputTokens = outcomes.map { it.usage.inputTokens.toDouble() }.average(),
            averageOutputTokens = outcomes.map { it.usage.outputTokens.toDouble() }.average(),
            averageCostUsd = if (costs.all { it != null }) costs.map { it!! }.average() else null,
            isLocal = isLocal,
        )
    }

    // Een tabel in het formaat van de overige rapporten, met een extrapolatie naar het hele archief.
    fun format(summaries: List<AnalysisSummary>, archiveSize: Int): String {
        val header = "| Model | Artikelen | Bruikbaar | Feiten (geldig) | Afgekeurd | Geldig aandeel | Tijd/artikel | Tokens in/uit | Kosten/1.000 | Kosten/$archiveSize | Tijd/$archiveSize |"
        val separator = "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|"
        val rows = summaries.map { s ->
            val cost1000 = s.costPer1000Usd
            val total = s.averageCostUsd?.times(archiveSize)
            val hours = s.averageDurationMs * archiveSize / 3_600_000.0
            "| ${s.label} | ${s.articles} | ${s.usable} | ${s.facts} | ${s.rejectedFacts} | ${String.format(DUTCH, "%.0f%%", s.validFactShare * 100)} | " +
                "${String.format(DUTCH, "%,.1f", s.averageDurationMs / 1000)} s | ${String.format(DUTCH, "%.0f", s.averageInputTokens)}/${String.format(DUTCH, "%.0f", s.averageOutputTokens)} | " +
                "${cost1000?.let { "$" + String.format(Locale.US, "%.3f", it) } ?: "?"}${if (s.isLocal) " (lokaal)" else ""} | ${total?.let { "$" + String.format(Locale.US, "%.2f", it) } ?: "?"} | " +
                "${String.format(DUTCH, "%.1f", hours)} uur |"
        }
        val reasons = summaries.filter { it.rejectedByReason.isNotEmpty() }.flatMap { s ->
            listOf("", "Afgekeurde feiten, ${s.label}:") + s.rejectedByReason.entries.sortedByDescending { it.value }.map { "- ${it.key}: ${it.value}" }
        }
        return (listOf(header, separator) + rows + reasons).joinToString("\n")
    }
}
