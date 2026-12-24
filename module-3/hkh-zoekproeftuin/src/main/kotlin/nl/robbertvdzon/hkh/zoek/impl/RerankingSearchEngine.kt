package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.MeasuredSearchEngine
import nl.robbertvdzon.hkh.zoek.Reranker
import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult

private const val NANOS_PER_MS = 1_000_000.0

// Zet een reranker achter een zoekmachine: de beste `candidates` resultaten van de eerste fase worden opnieuw gerangschikt.
// Er komen geen documenten bij of af: dezelfde kandidaten, een nieuwe volgorde.
class RerankingSearchEngine(
    private val firstStage: SearchEngine,
    private val reranker: Reranker,
    private val candidates: Int = 50,
    override val name: String = "${firstStage.name} + ${reranker.name}",
) : MeasuredSearchEngine {

    @Volatile
    override var lastStepTimingsMs: Map<String, Double> = emptyMap()
        private set

    override fun search(query: SearchQuery): List<SearchResult> {
        val start = System.nanoTime()
        val found = firstStage.search(query).take(candidates)
        val afterFirst = System.nanoTime()
        val reranked = reranker.rerank(query.vraag, found)
        val end = System.nanoTime()
        lastStepTimingsMs = linkedMapOf(
            "Eerste fase (${firstStage.name})" to (afterFirst - start) / NANOS_PER_MS,
            "Reranken van ${found.size} kandidaten" to (end - afterFirst) / NANOS_PER_MS,
        )
        return reranked
    }
}
