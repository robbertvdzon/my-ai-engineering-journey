package nl.robbertvdzon.hkh.zoek.benchmark

interface CutoffSummarizer {
    fun summarize(engineName: String, reports: List<QuestionReport>, cutoffs: List<Int>): CutoffSummary
}
