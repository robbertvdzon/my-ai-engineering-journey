package nl.robbertvdzon.hkh.zoek.benchmark

interface Summarizer {
    // Alleen de eerste k resultaten tellen mee voor recall en precision.
    fun summarize(engineName: String, reports: List<QuestionReport>, k: Int): EngineSummary
}
