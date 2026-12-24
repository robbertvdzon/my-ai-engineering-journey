package nl.robbertvdzon.hkh.zoek.analysis

// De cijfers van één modelvariant over een aantal artikelen.
data class AnalysisSummary(
    val label: String,
    val articles: Int,
    val reused: Int,
    // Artikelen met een volledige analyse (geldige JSON met samenvatting, onderwerpen en feiten).
    val usable: Int,
    val facts: Int,
    val rejectedFacts: Int,
    val rejectedByReason: Map<String, Int>,
    val averageDurationMs: Double,
    val averageInputTokens: Double,
    val averageOutputTokens: Double,
    // null als het model geen kosten meldde.
    val averageCostUsd: Double?,
    val isLocal: Boolean,
) {
    val validFactShare: Double get() = if (facts + rejectedFacts == 0) 0.0 else facts.toDouble() / (facts + rejectedFacts)
    val costPer1000Usd: Double? get() = averageCostUsd?.times(1000)
}
