package nl.robbertvdzon.hkh.zoek.speed.impl

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.impl.WeightedRanking
import nl.robbertvdzon.hkh.zoek.impl.reciprocalRankFusion
import nl.robbertvdzon.hkh.zoek.route.GraphFactFinder
import nl.robbertvdzon.hkh.zoek.speed.ProgressiveOutcome
import nl.robbertvdzon.hkh.zoek.speed.ProgressiveSearch
import nl.robbertvdzon.hkh.zoek.speed.SearchEvent
import nl.robbertvdzon.hkh.zoek.speed.SearchEventListener
import java.util.Collections
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors

private const val NANOS_PER_MS = 1_000_000.0
private val pool = Executors.newCachedThreadPool { Thread(it, "progressief-zoeker").apply { isDaemon = true } }

// Alle zoekmachines en de graph starten op hetzelfde moment. `parallel = false` doet precies hetzelfde na elkaar (voor de vergelijking).
class ParallelProgressiveSearch(
    private val components: List<HybridComponent>,
    private val facts: GraphFactFinder?,
    private val rrfK: Int = 60,
    private val candidates: Int = 50,
    private val parallel: Boolean = true,
) : ProgressiveSearch {

    override fun search(query: SearchQuery, listener: SearchEventListener): ProgressiveOutcome {
        val start = System.nanoTime()
        val events = Collections.synchronizedList(mutableListOf<SearchEvent>())
        fun elapsed() = (System.nanoTime() - start) / NANOS_PER_MS
        fun publish(event: SearchEvent) { events += event; listener.onEvent(event) }

        val tasks: List<() -> Pair<String, List<nl.robbertvdzon.hkh.zoek.SearchResult>?>> =
            components.filter { it.weight > 0.0 }.map { component ->
                { val results = component.engine.search(query).take(candidates); publish(SearchEvent(component.label, elapsed(), results, emptyList())); component.label to results }
            } + listOfNotNull(facts?.let { finder ->
                { val found = finder.findFacts(query); publish(SearchEvent("graph", elapsed(), emptyList(), found)); "graph" to null }
            })
        val done = if (parallel) tasks.map { task -> CompletableFuture.supplyAsync({ task() }, pool) }.map { it.join() } else tasks.map { it() }
        val allDone = elapsed()

        val rankings = done.mapNotNull { (label, results) -> results?.let { r -> WeightedRanking(label, components.first { it.label == label }.weight, r) } }
        val results = reciprocalRankFusion(rankings, rrfK).map { it.result }
        val snapshot = events.toList()
        return ProgressiveOutcome(
            results = results,
            facts = snapshot.flatMap { it.facts },
            events = snapshot.sortedBy { it.elapsedMs },
            timeToFirstResultMs = snapshot.filter { it.results.isNotEmpty() }.minOfOrNull { it.elapsedMs } ?: allDone,
            timeToFirstFactMs = snapshot.filter { it.facts.isNotEmpty() }.minOfOrNull { it.elapsedMs },
            timeToAllResultsMs = allDone,
            totalMs = elapsed(),
        )
    }
}
