package nl.robbertvdzon.hkh.zoek.cli.impl

import nl.robbertvdzon.hkh.zoek.cli.RagResultFormatter
import nl.robbertvdzon.hkh.zoek.rag.RagResult
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// Vraag, zoektijd, antwoord, bronnen met het letterlijke bewijs, en tijd, tokens en kosten van het taalmodel.
// Een afgekeurd antwoord staat er duidelijk als zodanig, met de redenen en wat het model schreef.
class TextRagResultFormatter : RagResultFormatter {

    override fun format(result: RagResult): String {
        val lines = mutableListOf(
            "Vraag: ${result.query.vraag}",
            "",
            "Zoeken: ${ms(result.searchMs)}",
            "Gevonden bronnen: ${result.sources.size}",
            "",
        )
        val answer = result.validation.answer
        if (!result.accepted) {
            lines += "AFGEKEURD (${result.validation.errors.size} bezwaren):"
            result.validation.errors.forEach { lines += "  - $it" }
            lines += ""
            lines += "Ongecontroleerd antwoord van het model:"
            lines += answer?.let { "[${it.status}] ${it.answer}" } ?: result.llm.text.trim()
        } else {
            answer!!
            lines += "Antwoord (${answer.status}):"
            lines += answer.answer
            lines += ""
            lines += "Bronnen:"
            val titles = result.sources.associate { it.document.id to it.document.titel }
            val cited = answer.claims.map { it.sourceId }.distinct()
            if (cited.isEmpty()) lines += "  (geen bronnen aangehaald)"
            cited.forEachIndexed { index, id ->
                lines += "[${index + 1}] $id — ${titles[id]}"
                answer.claims.filter { it.sourceId == id }.forEach { claim ->
                    lines += "    ${claim.text}"
                    lines += "    \"${claim.evidence}\""
                }
            }
        }
        lines += ""
        lines += "LLM: ${ms(result.llm.durationMs)} (${result.llm.model})"
        lines += "Inputtokens: ${String.format(DUTCH, "%,d", result.llm.inputTokens)}"
        lines += "Outputtokens: ${String.format(DUTCH, "%,d", result.llm.outputTokens)}"
        lines += "Kosten: ${result.llm.costUsd?.let { "$" + String.format(Locale.US, "%.4f", it) } ?: "onbekend"}"
        return lines.joinToString("\n")
    }

    private fun ms(value: Double) = String.format(DUTCH, "%,.0f ms", value)
}
