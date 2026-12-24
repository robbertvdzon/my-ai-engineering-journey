package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.HybridHit
import nl.robbertvdzon.hkh.zoek.HybridOutcome
import nl.robbertvdzon.hkh.zoek.HybridSearch
import nl.robbertvdzon.hkh.zoek.MeasuredSearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors

private const val NANOS_PER_MS = 1_000_000.0

// De zoekmachines wachten op database en Ollama, dus een eigen pool met threads die het afsluiten niet tegenhouden.
private val searchPool = Executors.newCachedThreadPool { runnable -> Thread(runnable, "hybride-zoeker").apply { isDaemon = true } }

// Combineert zoekmachines met gewogen Reciprocal Rank Fusion:  RRF(d) = som over zoekmachines van gewicht / (k + positie).
// Elke zoekmachine levert hooguit `candidates` documenten; documenten worden samengevoegd op document-ID.
// Een document dat een zoekmachine niet vond, krijgt daar geen punten. De zoekmachines zoeken tegelijk.
// Zoekmachines met gewicht 0 worden niet uitgevoerd.
class HybridSearchEngine(
    components: List<HybridComponent>,
    private val rrfK: Int = 60,
    private val candidates: Int = 50,
    override val name: String = "Hybrid (RRF)",
) : HybridSearch, MeasuredSearchEngine {
    private val components = components.filter { it.weight > 0.0 }

    // Per zoekmachine de eigen zoektijd (ze lopen tegelijk) en de tijd voor het combineren.
    @Volatile
    override var lastStepTimingsMs: Map<String, Double> = emptyMap()
        private set

    override fun search(query: SearchQuery): List<SearchResult> = searchDetailed(query).hits.map { it.result }

    override fun searchDetailed(query: SearchQuery): HybridOutcome {
        val timings = linkedMapOf<String, Double>()
        val futures = components.map { component ->
            CompletableFuture.supplyAsync({
                val start = System.nanoTime()
                val results = component.engine.search(query).take(candidates)
                Triple(component, results, (System.nanoTime() - start) / NANOS_PER_MS)
            }, searchPool)
        }
        val answers = futures.map { it.join() }
        answers.forEach { (component, _, ms) -> timings["${component.label} (parallel)"] = ms }

        val start = System.nanoTime()
        val rankings = answers.map { (component, results, _) -> WeightedRanking(component.label, component.weight, results) }
        val hits = reciprocalRankFusion(rankings, rrfK)
        timings["RRF combineren"] = (System.nanoTime() - start) / NANOS_PER_MS
        lastStepTimingsMs = timings

        return HybridOutcome(hits, answers.associate { (component, results, _) -> component.label to results })
    }
}

internal class WeightedRanking(val label: String, val weight: Double, val results: List<SearchResult>)

// Positie 1 is de beste. Bij gelijke score wint het document-ID, zodat de volgorde altijd dezelfde is.
internal fun reciprocalRankFusion(rankings: List<WeightedRanking>, k: Int): List<HybridHit> {
    val scores = linkedMapOf<String, Double>()
    val ranks = linkedMapOf<String, MutableMap<String, Int>>()
    val documents = linkedMapOf<String, SearchResult>()
    rankings.forEach { ranking ->
        ranking.results.forEachIndexed { index, result ->
            val id = result.document.id
            val rank = index + 1
            scores[id] = (scores[id] ?: 0.0) + ranking.weight / (k + rank)
            ranks.getOrPut(id) { linkedMapOf() }[ranking.label] = rank
            // Het eerste resultaat met een fragment (vectorzoeken) bepaalt wat we laten zien.
            val known = documents[id]
            if (known == null || (known.fragment == null && result.fragment != null)) documents[id] = result
        }
    }
    return scores.entries
        .sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
        .map { (id, score) -> HybridHit(documents.getValue(id).copy(score = score), ranks.getValue(id)) }
}
