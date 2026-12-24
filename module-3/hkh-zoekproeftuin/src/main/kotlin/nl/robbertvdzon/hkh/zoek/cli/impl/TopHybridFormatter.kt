package nl.robbertvdzon.hkh.zoek.cli.impl

import nl.robbertvdzon.hkh.zoek.HybridHit
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.cli.HybridResultFormatter
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

class TopHybridFormatter : HybridResultFormatter {

    override fun formatHybrid(title: String, hits: List<HybridHit>, limit: Int, timeMs: Double): String {
        val header = "=== $title — ${String.format(DUTCH, "%.1f", timeMs)} ms, ${hits.size} kandidaten ==="
        if (hits.isEmpty()) return "$header\n  (niets gevonden)"
        val labels = hits.flatMap { it.ranks.keys }.distinct()
        val rows = hits.take(limit).mapIndexed { index, hit ->
            val ranks = labels.joinToString(" · ") { label -> "$label ${hit.ranks[label]?.toString() ?: "–"}" }
            "${(index + 1).toString().padStart(2)}. ${hit.result.document.id}  (RRF ${String.format(DUTCH, "%.5f", hit.result.score)})  [$ranks]\n" +
                "    ${hit.result.document.titel}"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    override fun formatReranked(title: String, before: List<SearchResult>, after: List<SearchResult>, limit: Int, timeMs: Double): String {
        val header = "=== $title — ${String.format(DUTCH, "%.1f", timeMs)} ms voor ${after.size} kandidaten ==="
        val positionBefore = before.mapIndexed { index, result -> result.document.id to index + 1 }.toMap()
        val rows = after.take(limit).mapIndexed { index, result ->
            val was = positionBefore.getValue(result.document.id)
            val move = when {
                was > index + 1 -> "▲ was #$was"
                was < index + 1 -> "▼ was #$was"
                else -> "= was #$was"
            }
            "${(index + 1).toString().padStart(2)}. ${result.document.id}  (score ${String.format(DUTCH, "%.2f", result.score)}, $move)\n" +
                "    ${result.document.titel}"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    override fun formatSource(number: Int, result: SearchResult): String {
        val document = result.document
        return "--- #$number ${document.id} (${document.publicatiedatum.ifBlank { "geen datum" }}) ---\n${document.tekst}\n---"
    }
}
