package nl.robbertvdzon.hkh.zoek.cli.impl

import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.cli.ResultFormatter
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")
private const val DESCRIPTION_LENGTH = 170

// Per resultaat: rang, bronnummer, score, titel en een korte beschrijving (de tekst na de titelregel).
class TopResultFormatter : ResultFormatter {

    override fun format(engineName: String, results: List<SearchResult>, totalFound: Int, timeMs: Double): String {
        val header = "=== $engineName — ${String.format(DUTCH, "%.1f", timeMs)} ms, $totalFound resultaten ==="
        if (results.isEmpty()) return "$header\n  (niets gevonden)"
        val rows = results.mapIndexed { index, result ->
            val document = result.document
            val description = (result.fragment ?: document.tekst.lines().drop(1).joinToString(" · ")).replace(Regex("\\s+"), " ").take(DESCRIPTION_LENGTH)
            "${(index + 1).toString().padStart(2)}. ${document.id}  (score ${score(result.score)})\n" +
                "    ${document.titel}\n" +
                "    $description"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    private fun score(value: Double) = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(DUTCH, "%.3f", value)
}
