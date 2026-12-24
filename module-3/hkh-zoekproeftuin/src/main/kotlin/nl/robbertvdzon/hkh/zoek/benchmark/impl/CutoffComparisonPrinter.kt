package nl.robbertvdzon.hkh.zoek.benchmark.impl

import nl.robbertvdzon.hkh.zoek.benchmark.CutoffSummary
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// Eén tabel met Recall en Precision bij meerdere afkapgrenzen, plus zoektijd.
class CutoffComparisonPrinter(private val cutoffs: List<Int>) {

    fun format(summaries: List<CutoffSummary>): String {
        val recallHeader = cutoffs.joinToString(" | ") { "R@${label(it)}" }
        val precisionHeader = cutoffs.filter { it != CutoffSummary.ALL_RESULTS }.joinToString(" | ") { "P@$it" }
        val header = "| Zoekmachine | $recallHeader | $precisionHeader | Zoektijd | Gem. aantal resultaten | Zonder bron |"
        val separator = "|---|" + "---:|".repeat(cutoffs.size + cutoffs.count { it != CutoffSummary.ALL_RESULTS } + 3)
        val rows = summaries.map { summary ->
            val recalls = cutoffs.joinToString(" | ") { number(summary.recallAt.getValue(it), 2) }
            val precisions = cutoffs.filter { it != CutoffSummary.ALL_RESULTS }.joinToString(" | ") { number(summary.precisionAt.getValue(it), 2) }
            "| ${summary.engineName} | $recalls | $precisions | ${number(summary.averageTimeMs, 1)} ms | ${number(summary.averageResultCount, 0)} | ${summary.hitsWithoutSource} |"
        }
        val steps = summaries.filter { it.averageStepTimingsMs.isNotEmpty() }.flatMap { summary ->
            listOf("", "Zoektijd per stap, ${summary.engineName} (gemiddeld per vraag):") +
                summary.averageStepTimingsMs.map { (step, ms) -> "- $step: ${number(ms, 1)} ms" }
        }
        return (listOf(header, separator) + rows + steps + listOf("") + definitions()).joinToString("\n")
    }

    private fun definitions() = listOf(
        "R@k: vereiste bronnen in de eerste k resultaten / alle vereiste bronnen. R@alle: over alle resultaten die de zoekmachine teruggaf",
        "(hybrid: de hele kandidatenpool; vector: maximaal het aantal kandidaten; FTS en fuzzy: alle treffers).",
        "P@k: vereiste bronnen in de eerste k resultaten / aantal resultaten in die eerste k. Vragen zonder bron tellen niet mee in R en P;",
        "'Zonder bron' telt de resultaten bij die vragen (elke treffer is daar ruis).",
    )

    private fun label(k: Int) = if (k == CutoffSummary.ALL_RESULTS) "alle" else k.toString()
    private fun number(value: Double, decimals: Int) = String.format(DUTCH, "%.${decimals}f", value)
}
