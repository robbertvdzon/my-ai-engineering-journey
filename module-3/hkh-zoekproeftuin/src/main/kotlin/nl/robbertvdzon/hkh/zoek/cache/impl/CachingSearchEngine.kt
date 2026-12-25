package nl.robbertvdzon.hkh.zoek.cache.impl

import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.cache.IndexVersionProvider

// Bewaart zoekresultaten. De sleutel bevat alles wat het resultaat bepaalt: de zoekmachine (naam met alle instellingen),
// de vraag, de zoektermen en de vingerafdruk van de index. Verandert de index, dan past een oude sleutel niet meer en wordt opnieuw gezocht.
// Met `version = null` bestaat die controle niet: dat is de naïeve cache, alleen bedoeld om verouderde resultaten te laten zien.
class CachingSearchEngine(
    private val delegate: SearchEngine,
    private val version: IndexVersionProvider?,
    maxEntries: Int = 500,
) : SearchEngine {
    override val name: String get() = delegate.name
    val cache = LruCache<String, List<SearchResult>>(maxEntries)

    override fun search(query: SearchQuery): List<SearchResult> {
        val key = listOf(delegate.name, version?.version().orEmpty(), query.vraag, query.zoektermen.joinToString("\u0001")).joinToString("\u0000")
        cache.get(key)?.let { return it }
        return delegate.search(query).also { cache.put(key, it) }
    }
}
