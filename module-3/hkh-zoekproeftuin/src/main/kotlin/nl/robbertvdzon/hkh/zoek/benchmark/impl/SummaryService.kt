package nl.robbertvdzon.hkh.zoek.benchmark.impl

import nl.robbertvdzon.hkh.zoek.benchmark.EngineSummary
import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport
import nl.robbertvdzon.hkh.zoek.benchmark.Summarizer

// Recall@k:    welk deel van de vereiste bronnen staat in de eerste k resultaten.
// Precision@k: welk deel van de eerste k resultaten is een vereiste bron.
//              Staan er minder dan k resultaten, dan telt het aantal dat er is. Geen resultaten bij een vraag mét
//              vereiste bronnen geeft 0: er is niets goeds teruggegeven.
// Beide zijn gemiddelden per vraag, alleen over vragen met vereiste bronnen. Vragen zonder bron tellen
// apart: daar is elke treffer ruis.
class SummaryService : Summarizer {

    override fun summarize(engineName: String, reports: List<QuestionReport>, k: Int): EngineSummary {
        val withSources = reports.filter { it.question.requiredSourceIds.isNotEmpty() }

        val recalls = withSources.map { report ->
            val required = report.question.requiredSourceIds
            hitsInTop(report, k).size.toDouble() / required.size
        }
        val precisions = withSources.map { report ->
            val top = report.results.take(k)
            if (top.isEmpty()) 0.0 else hitsInTop(report, k).size.toDouble() / top.size
        }

        return EngineSummary(
            engineName = engineName,
            recallAtK = recalls.averageOrZero(),
            precisionAtK = precisions.averageOrZero(),
            averageTimeMs = reports.map { it.searchTimeMs }.averageOrZero(),
            hitsWithoutSource = reports.filter { it.question.requiredSourceIds.isEmpty() }.sumOf { it.results.size },
            averageStepTimingsMs = averageSteps(reports),
        )
    }

    private fun averageSteps(reports: List<QuestionReport>): Map<String, Double> =
        reports.flatMap { it.stepTimingsMs.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.average() }

    private fun hitsInTop(report: QuestionReport, k: Int): List<String> =
        report.results.take(k).map { it.document.id }.filter { it in report.question.requiredSourceIds }

    private fun List<Double>.averageOrZero() = if (isEmpty()) 0.0 else average()
}
