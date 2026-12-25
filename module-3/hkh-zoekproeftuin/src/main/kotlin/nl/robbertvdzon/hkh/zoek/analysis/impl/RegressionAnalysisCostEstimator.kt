package nl.robbertvdzon.hkh.zoek.analysis.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisCostEstimate
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisCostEstimator
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisOutcome
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisSettings
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisStore
import nl.robbertvdzon.hkh.zoek.llm.impl.PROVIDER_OLLAMA

class RegressionAnalysisCostEstimator(
    private val store: AnalysisStore,
    private val settings: AnalysisSettings,
) : AnalysisCostEstimator {

    override fun estimate(allRecords: List<Document>, mode: AnalysisMode): List<AnalysisCostEstimate> {
        val words = allRecords.associate { it.id to wordCount(it) }
        return settings.variants.mapNotNull { variant ->
            val points = store.loadAll(variant.provider, variant.model, settings.promptVersion, mode).values.filter { it.usable && it.documentId in words }
            if (points.size < MINIMUM_POINTS) return@mapNotNull null
            val x = points.map { words.getValue(it.documentId).toDouble() }
            fun total(selector: (AnalysisOutcome) -> Double?): Double? {
                val y = points.map { selector(it) ?: return null }
                val (a, b) = fit(x, y)
                return allRecords.sumOf { maxOf(0.0, a + b * words.getValue(it.id)) }
            }
            val local = variant.provider == PROVIDER_OLLAMA
            AnalysisCostEstimate(
                variantId = variant.id, model = variant.model, measuredDocuments = points.size, averageWordsMeasured = x.average(),
                measuredCostPer1000 = if (local) null else points.mapNotNull { it.usage.costUsd }.average() * 1000,
                totalCostUsd = if (local) null else total { it.usage.costUsd },
                totalHours = total { it.usage.durationMs }?.let { it / 3_600_000 },
                totalInputTokens = total { it.usage.inputTokens.toDouble() },
                totalOutputTokens = total { it.usage.outputTokens.toDouble() },
                totalFacts = total { it.analysis!!.facts.size.toDouble() },
            )
        }
    }

    private fun wordCount(document: Document) = document.tekst.split(Regex("\\s+")).size

    // y = a + b·x, kleinste kwadraten.
    private fun fit(x: List<Double>, y: List<Double>): Pair<Double, Double> {
        val mx = x.average()
        val my = y.average()
        val sxx = x.sumOf { (it - mx) * (it - mx) }
        val b = if (sxx == 0.0) 0.0 else x.indices.sumOf { (x[it] - mx) * (y[it] - my) } / sxx
        return (my - b * mx) to b
    }

    private companion object { const val MINIMUM_POINTS = 10 }
}
