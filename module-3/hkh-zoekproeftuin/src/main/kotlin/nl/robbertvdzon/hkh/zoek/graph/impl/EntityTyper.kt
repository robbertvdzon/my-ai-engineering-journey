package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.graph.GraphSettings
import nl.robbertvdzon.hkh.zoek.graph.Ontology

data class TypedName(
    val typeId: String,
    val properName: Boolean,
)

// Bepaalt het entiteitstype van een naam met regels: bekende locaties, woorden uit de ontologie, de vorm van een persoonsnaam
// en als laatste het verwachte type van de relatie (domein of bereik). Een naam die niets oplevert, is ONBEKEND.
class EntityTyper(
    private val ontology: Ontology,
    private val settings: GraphSettings,
    private val normalizer: NameNormalizer,
    private val persons: PersonNameParser,
) {
    private val locationKeys: Map<String, String> = ontology.locations.flatMap { location ->
        (listOf(location.name) + location.variants).map { normalizer.key(it) to normalizer.key(location.name) }
    }.toMap()

    // De hoofdvorm van een bekende locatie, of null.
    fun canonicalLocation(key: String): String? = locationKeys[key]

    fun type(name: CleanName, hint: String?): TypedName {
        if (canonicalLocation(name.key) != null) return TypedName("PLAATS", true)
        val words = name.display.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > settings.maxNameWords) return TypedName("ONBEKEND", false)

        val person = persons.parse(name.display)
        val lower = name.display.lowercase()
        val rule = ontology.entityRules.firstOrNull { it.pattern.containsMatchIn(lower) }
        if (rule != null && !name.commonNoun) return TypedName(rule.typeId, isProperName(name, words, rule.typeId, lower))
        if (rule != null) return TypedName(rule.typeId, false)

        if (person != null && !name.commonNoun) return TypedName("PERSOON", true)
        if (hint != null && hint != "ENTITEIT" && words.size <= 2) {
            // Alleen een voornaam of achternaam: past bij het verwachte type, maar is te algemeen om op te koppelen.
            return TypedName(hint, false)
        }
        return TypedName("ONBEKEND", false)
    }

    // Een eigennaam heeft een hoofdletter buiten het typewoord zelf: "Mariakerk", "Kasteel Assumburg", "Rijksstraatweg 219".
    private fun isProperName(name: CleanName, words: List<String>, typeId: String, lower: String): Boolean {
        if (name.commonNoun) return false
        if (typeId == "ADRES") return words.first().first().isUpperCase()
        if (words.size == 1) {
            val rule = ontology.entityRules.first { it.typeId == typeId && it.pattern.containsMatchIn(lower) }
            val keyword = rule.pattern.find(lower)!!.value.trim()
            return words[0].first().isUpperCase() && keyword.length < lower.length
        }
        return words.count { it.first().isUpperCase() } >= 2
    }
}
