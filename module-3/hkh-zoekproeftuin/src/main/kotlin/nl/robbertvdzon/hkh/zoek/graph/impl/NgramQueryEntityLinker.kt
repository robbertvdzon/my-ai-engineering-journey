package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.graph.EntityMatch
import nl.robbertvdzon.hkh.zoek.graph.GraphSettings
import nl.robbertvdzon.hkh.zoek.graph.KnowledgeGraphService
import nl.robbertvdzon.hkh.zoek.graph.LinkedEntity
import nl.robbertvdzon.hkh.zoek.graph.QueryEntityLinker

// Probeert alle reeksen van 1 tot 4 opeenvolgende woorden uit de vraag als naam, de langste eerst. Woorden die al bij een
// langere naam horen, tellen niet nog eens mee ("Jan" in "Jan de Vries").
//
// Voorzichtig koppelen, want een verkeerde koppeling voegt ruis toe aan het zoekresultaat:
//  - een naam in een vraag heeft een hoofdletter (behalve als eerste woord van de zin), dus "gemeente" of "onder" wordt nooit een naam;
//  - de entiteit heeft zelf een naam met hoofdletter ("muziekschool" is een algemeen woord) en geen genegeerd type (zie properties);
//  - een gedeeltelijke match is alleen toegestaan voor een achternaam bij een persoon ("Henneman" vindt "Nicolaas Henneman").
class NgramQueryEntityLinker(
    private val graph: KnowledgeGraphService,
    private val settings: GraphSettings,
    private val normalizer: NameNormalizer,
    // Is dit een bekende plaats? Een plaatsnaam in een vraag is geen achternaam (Castricum, Heemskerk).
    private val isKnownPlace: (String) -> Boolean,
    private val maxWords: Int = 4,
    private val perPhrase: Int = 3,
) : QueryEntityLinker {

    override fun link(query: SearchQuery): List<LinkedEntity> {
        val words = query.vraag.split(Regex("[^\\p{L}\\p{N}.'-]+")).map { it.trim('.', '-', '\'') }.filter { it.isNotEmpty() }
        val covered = BooleanArray(words.size)
        val linked = mutableListOf<LinkedEntity>()
        for (length in minOf(maxWords, words.size) downTo 1) {
            for (start in 0..words.size - length) {
                val range = start until start + length
                if (range.any { covered[it] }) continue
                val phrase = words.slice(range)
                if (!looksLikeName(phrase, start)) continue
                val matches = graph.findEntityMatches(phrase.joinToString(" "), settings.searchThreshold)
                    .filter { acceptable(it, phrase) }.distinctBy { it.entity.id }.take(perPhrase)
                if (matches.isEmpty()) continue
                range.forEach { covered[it] = true }
                matches.forEach { linked += LinkedEntity(phrase.joinToString(" "), it) }
            }
        }
        return linked
    }

    private fun looksLikeName(phrase: List<String>, start: Int): Boolean {
        val lower = phrase.map { it.lowercase() }
        if (lower.all { it in settings.stopwords }) return false
        if (isKnownPlace(normalizer.key(phrase.joinToString(" ")))) return false
        // Een naam begint of eindigt niet met een stopwoord; voorvoegsels als "van" en "de" mogen in het midden staan.
        if (lower.first() in settings.stopwords || lower.last() in settings.stopwords) return false
        return phrase.indices.any { i -> phrase[i].first().isUpperCase() && !(start + i == 0 && phrase.size == 1) } &&
            (phrase.size > 1 || normalizer.key(phrase.single()).length >= 4)
    }

    private fun acceptable(match: EntityMatch, phrase: List<String>): Boolean {
        val entity = match.entity
        if (entity.typeId in settings.ignoredTypes) return false
        if (!entity.name.first().isUpperCase() && !entity.name.first().isDigit()) return false
        if (match.score >= 1.0) return true
        // Gedeeltelijk: alleen een achternaam, dus het woord uit de vraag is niet de eerste voornaam ("Simon" is geen achternaam).
        val tokens = normalizer.key(entity.name).split(' ')
        return entity.typeId == "PERSOON" && phrase.size == 1 && normalizer.key(phrase.single()) in tokens.drop(1)
    }
}
