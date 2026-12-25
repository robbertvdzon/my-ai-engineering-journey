package nl.robbertvdzon.hkh.zoek.route.impl

import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.impl.readResults
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import nl.robbertvdzon.hkh.zoek.route.GraphFact
import nl.robbertvdzon.hkh.zoek.route.GraphFactFinder
import nl.robbertvdzon.hkh.zoek.route.QueryRoute
import nl.robbertvdzon.hkh.zoek.route.QueryRouter
import nl.robbertvdzon.hkh.zoek.route.RoutedAnswer
import nl.robbertvdzon.hkh.zoek.route.RoutedSearch

// Voert de gekozen route uit. De graph-routes leveren de bronnen van de gevonden feiten (meest genoemde bron eerst);
// vinden ze niets, dan valt de vraag terug op hybrid search, zodat een foute of onvolledige route nooit tot lege resultaten leidt.
class RoutedSearchService(
    private val router: QueryRouter,
    private val facts: GraphFactFinder,
    private val hybrid: SearchEngine,
    private val database: Database,
    private val schema: String,
) : RoutedSearch {

    override fun answer(query: SearchQuery): RoutedAnswer {
        val start = System.nanoTime()
        val decision = router.route(query)
        var used = decision.route
        var found: List<GraphFact> = emptyList()
        var results: List<SearchResult> = emptyList()
        when (decision.route) {
            QueryRoute.GRAPH_FACT, QueryRoute.GRAPH_PATH -> {
                found = if (decision.route == QueryRoute.GRAPH_FACT) facts.findFacts(query) else facts.findConnection(query)
                // Geen feiten: terugval op hybrid. Wel feiten maar de bronnen staan niet in dit archief (de fictieve controleartikelen):
                // dan blijven de feiten staan en komen de documenten uit hybrid search.
                if (found.isEmpty()) used = QueryRoute.HYBRID else results = documentsOf(found)
            }
            else -> Unit
        }
        if (results.isEmpty()) results = hybrid.search(query)
        return RoutedAnswer(decision, used, results, found, decision.route == QueryRoute.HYBRID_RAG, (System.nanoTime() - start) / 1_000_000.0)
    }

    private fun documentsOf(facts: List<GraphFact>): List<SearchResult> {
        val counts = facts.flatMap { it.documentIds }.groupingBy { it }.eachCount()
        if (counts.isEmpty()) return emptyList()
        val sql = "SELECT id, title, publication_date, original_text, 0 AS score FROM ${requireSafeName(schema)}.documents WHERE id = ANY(?)"
        val documents = database.withConnection { c ->
            c.prepareStatement(sql).use { s ->
                s.setArray(1, c.createArrayOf("text", counts.keys.toTypedArray()))
                s.executeQuery().use { readResults(it) }
            }
        }
        return documents.sortedWith(compareByDescending<SearchResult> { counts.getValue(it.document.id) }.thenBy { it.document.id })
            .map { it.copy(score = counts.getValue(it.document.id).toDouble()) }
    }
}
