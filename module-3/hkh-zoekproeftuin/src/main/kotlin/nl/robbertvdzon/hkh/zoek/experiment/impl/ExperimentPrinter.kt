package nl.robbertvdzon.hkh.zoek.experiment.impl

import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport

// Per variant: wat is gevonden, wat gemist en wat is er te veel gevonden.
class ExperimentPrinter {

    fun format(title: String, changes: String, question: String, required: List<String>, rows: List<Pair<String, QuestionReport>>): String {
        val lines = mutableListOf(
            "## $title",
            "Vraag: $question — vereist: ${required.joinToString()}",
            "Wat verandert: $changes",
            "",
            "| Variant | Gevonden (in volgorde) | Gemist | Te veel |",
            "|---|---|---|---|",
        )
        rows.forEach { (name, report) ->
            val found = report.results.joinToString(", ") { it.document.id }.ifEmpty { "—" }
            val missed = (report.question.requiredSourceIds - report.foundRequired.toSet()).joinToString(", ").ifEmpty { "—" }
            val extra = report.extraSourceIds.joinToString(", ").ifEmpty { "—" }
            lines += "| $name | $found | $missed | $extra |"
        }
        return lines.joinToString("\n")
    }
}
