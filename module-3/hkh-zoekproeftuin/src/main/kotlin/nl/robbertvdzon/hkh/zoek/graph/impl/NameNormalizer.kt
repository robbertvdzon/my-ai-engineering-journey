package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.graph.GraphSettings
import java.text.Normalizer

// Een naam na het opschonen.
data class CleanName(
    val display: String,
    val key: String,
    // Andere schrijfwijzen die in de naam zaten, bijvoorbeeld de bijnaam in "Sjaak (Izaak Jan) Kranendonk".
    val extraAliases: List<String>,
    // Een lidwoord gevolgd door een gewoon woord ("De foto", "Het bedrijf") is een soortnaam, geen eigennaam.
    val commonNoun: Boolean,
)

class NameNormalizer(private val settings: GraphSettings) {

    fun clean(raw: String): CleanName {
        var text = raw.trim().trim('"', '\'', '“', '”', '‘', '’', ' ').replace(Regex("\\s+"), " ").trimEnd('.', ',', ';', ':').trim()
        val aliases = mutableListOf<String>()

        // "Sjaak (Izaak Jan) Kranendonk": de naam tussen haakjes is de volledige voornaam, de eerste is de roepnaam.
        Regex("^(\\p{Lu}[\\p{L}'-]+) \\(([^)]+)\\) (.+)$").matchEntire(text)?.let {
            aliases += "${it.groupValues[1]} ${it.groupValues[3]}"
            text = "${it.groupValues[2]} ${it.groupValues[3]}"
        } ?: Regex("^(.+?) \\((\\p{Lu}[\\p{L}'-]+)\\)$").matchEntire(text)?.takeIf { looksLikeName(it.groupValues[1]) }?.let {
            aliases += it.groupValues[2]
            text = it.groupValues[1]
        }

        val words = text.split(' ').filter { it.isNotEmpty() }
        val startsWithArticle = words.firstOrNull()?.lowercase() in settings.articles
        val withoutArticle = if (startsWithArticle) words.drop(1) else words
        val commonNoun = startsWithArticle && withoutArticle.firstOrNull()?.firstOrNull()?.isLowerCase() == true
        val display = withoutArticle.joinToString(" ").ifEmpty { text }
        return CleanName(display, key(display), aliases.distinct(), commonNoun)
    }

    // Een bijnaam tussen haakjes hoort alleen bij een naam, niet bij een beschrijving als "Daar waar de wever woonde".
    private fun looksLikeName(text: String): Boolean {
        val words = text.split(' ').filter { it.isNotEmpty() }
        return words.size <= 4 && words.all { it.first().isUpperCase() || it.lowercase() in settings.particles }
    }

    // Kleine letters, zonder accenten en leestekens; cijfers blijven.
    fun key(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
}
