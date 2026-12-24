package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult

// Een woord is een aaneengesloten reeks letters en cijfers: "12A" is dus een ander woord dan "12".
private val WORD = Regex("[\\p{L}\\p{N}]+")

// Eenvoudigste zoeker: telt hoeveel verschillende zoektermen als heel woord in de tekst staan.
// Zoekt alleen in de documenttekst, niet in titel of datum.
class KeywordSearchEngine(
    private val documents: List<Document>,
    override val name: String = "Kotlin KeywordSearchEngine",
) : SearchEngine {

    // De woorden van elk document worden een keer bepaald, niet bij elke vraag.
    private val wordsPerDocument: Map<String, Set<String>> =
        documents.associate { it.id to words(it.tekst) }

    override fun search(query: SearchQuery): List<SearchResult> {
        val terms = query.zoektermen.flatMap { words(it) }.toSet()

        return documents
            .map { SearchResult(it, score(it, terms).toDouble()) }
            .filter { it.score > 0 }
            .sortedWith(compareByDescending<SearchResult> { it.score }.thenBy { it.document.id })
    }

    // Eén punt per unieke zoekterm die in het document voorkomt.
    private fun score(document: Document, terms: Set<String>): Int {
        val present = wordsPerDocument.getValue(document.id)
        return terms.count { it in present }
    }

    private fun words(text: String): Set<String> =
        WORD.findAll(text.lowercase()).map { it.value }.toSet()
}
