package nl.robbertvdzon.hkh.zoek.benchmark.impl

import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport
import java.util.Locale

private const val FRAGMENT_LENGTH = 140
private val DUTCH = Locale.forLanguageTag("nl-NL")

// Zet de rapporten om in leesbare tekst, in het formaat van de opdracht.
class ReportPrinter {

    fun format(reports: List<QuestionReport>): String =
        reports.joinToString("\n\n") { format(it) } + "\n\n" + summary(reports)

    private fun format(report: QuestionReport): String {
        val lines = mutableListOf("Vraag: ${report.question.query.vraag}", "")

        if (report.results.isEmpty()) lines += "Geen treffers."
        report.results.forEachIndexed { index, result ->
            lines += "${index + 1}. ${result.document.id} — score ${score(result.score)}"
            result.fragment?.let { lines += "     fragment: ${it.replace(Regex("\\s+"), " ").take(FRAGMENT_LENGTH)}" }
        }

        lines += ""
        lines += coverage(report)
        // Bij vragen zonder bron is dit de interessante regel: alles wat hier staat, is ruis.
        if (report.extraSourceIds.isNotEmpty()) lines += "Niet vereist, wel gevonden: ${report.extraSourceIds.joinToString()}"
        lines += "Zoektijd: ${String.format(DUTCH, "%.3f", report.searchTimeMs)} ms"
        report.stepTimingsMs.forEach { (step, ms) -> lines += "  - $step: ${String.format(DUTCH, "%.3f", ms)} ms" }
        return lines.joinToString("\n")
    }

    // Hele getallen zonder decimalen (de punten van de trefwoordzoeker), de rest met drie decimalen.
    private fun score(value: Double) =
        if (value % 1.0 == 0.0) value.toInt().toString() else String.format(DUTCH, "%.3f", value)

    private fun coverage(report: QuestionReport): String {
        val required = report.question.requiredSourceIds
        if (required.isEmpty()) return "Vereiste bronnen: geen (er is geen bron met het antwoord)"
        val missing = required - report.foundRequired.toSet()
        val missingText = if (missing.isEmpty()) "" else " — mist ${missing.joinToString()}"
        return "Vereiste bronnen gevonden: ${report.foundRequired.size}/${required.size}$missingText"
    }

    // Totaal over de vragen waar bronnen vereist zijn.
    private fun summary(reports: List<QuestionReport>): String {
        val withSources = reports.filter { it.question.requiredSourceIds.isNotEmpty() }
        val found = withSources.sumOf { it.foundRequired.size }
        val required = withSources.sumOf { it.question.requiredSourceIds.size }
        val noSourceHits = reports.filter { it.question.requiredSourceIds.isEmpty() }.sumOf { it.results.size }
        return "Samenvatting: $found/$required vereiste bronnen gevonden, $noSourceHits treffers bij vragen zonder bron."
    }
}
