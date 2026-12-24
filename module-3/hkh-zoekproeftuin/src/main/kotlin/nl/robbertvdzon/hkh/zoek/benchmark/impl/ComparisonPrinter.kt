package nl.robbertvdzon.hkh.zoek.benchmark.impl

import nl.robbertvdzon.hkh.zoek.benchmark.EngineSummary
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// Zet de samenvattingen van meerdere zoekmachines in één tabel.
class ComparisonPrinter(private val k: Int) {

    fun format(summaries: List<EngineSummary>): String {
        val header = "| Zoekmachine | Recall@$k | Precision@$k | Zoektijd (gem.) | Treffers zonder bron |"
        val separator = "|---|---:|---:|---:|---:|"
        val rows = summaries.map {
            "| ${it.engineName} | ${number(it.recallAtK, 2)} | ${number(it.precisionAtK, 2)} | ${number(it.averageTimeMs, 3)} ms | ${it.hitsWithoutSource} |"
        }
        return (listOf(header, separator) + rows).joinToString("\n")
    }

    private fun number(value: Double, decimals: Int) = String.format(DUTCH, "%.${decimals}f", value)
}
