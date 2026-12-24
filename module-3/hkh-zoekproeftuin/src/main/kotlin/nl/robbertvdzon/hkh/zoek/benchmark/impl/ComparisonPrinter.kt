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
        return (listOf(header, separator) + rows + stepTimings(summaries) + listOf("") + definitions()).joinToString("\n")
    }

    // Alleen zoekmachines met stappen krijgen hier een regel; de totale zoektijd in de tabel is de som van de stappen.
    private fun stepTimings(summaries: List<EngineSummary>): List<String> =
        summaries.filter { it.averageStepTimingsMs.isNotEmpty() }.flatMap { summary ->
            listOf("", "Zoektijd per stap, ${summary.engineName} (gemiddeld per vraag):") +
                summary.averageStepTimingsMs.map { (step, ms) -> "- $step: ${number(ms, 3)} ms" }
        }

    // De definities horen bij de cijfers: Precision@k wordt vaak met een vaste noemer k berekend, wij niet.
    private fun definitions() = listOf(
        "Recall@$k: vereiste bronnen in de eerste $k resultaten / alle vereiste bronnen.",
        "Precision@$k: vereiste bronnen in de eerste $k resultaten / aantal resultaten in die eerste $k (dus niet altijd $k).",
        "Geen resultaten bij een vraag met vereiste bronnen: precision 0. Vragen zonder bron tellen niet mee in beide gemiddelden.",
    )

    private fun number(value: Double, decimals: Int) = String.format(DUTCH, "%.${decimals}f", value)
}
