package nl.robbertvdzon.hkh.zoek.benchmark

// De cijfers van één zoekmachine bij meerdere afkapgrenzen (Recall@3, @10, @50 en over alle teruggegeven resultaten).
// Sleutel van de maps: k, of ALL_RESULTS voor alle resultaten die de zoekmachine teruggaf.
data class CutoffSummary(
    val engineName: String,
    val recallAt: Map<Int, Double>,
    val precisionAt: Map<Int, Double>,
    val averageTimeMs: Double,
    val averageResultCount: Double,
    val hitsWithoutSource: Int,
    val averageStepTimingsMs: Map<String, Double> = emptyMap(),
) {
    companion object {
        const val ALL_RESULTS = Int.MAX_VALUE
    }
}
