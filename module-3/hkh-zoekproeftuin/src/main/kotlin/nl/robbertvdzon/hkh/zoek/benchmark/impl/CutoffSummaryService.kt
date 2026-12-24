package nl.robbertvdzon.hkh.zoek.benchmark.impl

import nl.robbertvdzon.hkh.zoek.benchmark.CutoffSummarizer
import nl.robbertvdzon.hkh.zoek.benchmark.CutoffSummary
import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport

// Hergebruikt de definities van SummaryService (Recall@k, Precision@k) voor meerdere k tegelijk.
class CutoffSummaryService(private val summarizer: SummaryService = SummaryService()) : CutoffSummarizer {

    override fun summarize(engineName: String, reports: List<QuestionReport>, cutoffs: List<Int>): CutoffSummary {
        val perCutoff = cutoffs.associateWith { summarizer.summarize(engineName, reports, it) }
        val any = perCutoff.values.first()
        return CutoffSummary(
            engineName = engineName,
            recallAt = perCutoff.mapValues { it.value.recallAtK },
            precisionAt = perCutoff.mapValues { it.value.precisionAtK },
            averageTimeMs = any.averageTimeMs,
            averageResultCount = reports.map { it.results.size.toDouble() }.average(),
            hitsWithoutSource = any.hitsWithoutSource,
            averageStepTimingsMs = any.averageStepTimingsMs,
        )
    }
}
