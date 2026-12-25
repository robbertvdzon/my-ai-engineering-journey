package nl.robbertvdzon.hkh.zoek.analysis

import nl.robbertvdzon.hkh.zoek.Document

// Wat het kost om alle records met één model te analyseren, geschat uit de gemeten analyses van de proefset.
data class AnalysisCostEstimate(
    val variantId: String,
    val model: String,
    val measuredDocuments: Int,
    val averageWordsMeasured: Double,
    // null bij een lokaal model (geen kosten).
    val measuredCostPer1000: Double?,
    val totalCostUsd: Double?,
    val totalHours: Double?,
    val totalInputTokens: Double?,
    val totalOutputTokens: Double?,
    // Geschat aantal geldige feiten in het hele archief.
    val totalFacts: Double?,
)

// De proefset bevat langere artikelen dan het archief (mediaan 32 woorden). Daarom een rechte lijn door kosten, tijd, tokens en
// aantal feiten tegen het aantal woorden, toegepast op de woordaantallen van alle records.
interface AnalysisCostEstimator {
    fun estimate(allRecords: List<Document>, mode: AnalysisMode): List<AnalysisCostEstimate>
}
