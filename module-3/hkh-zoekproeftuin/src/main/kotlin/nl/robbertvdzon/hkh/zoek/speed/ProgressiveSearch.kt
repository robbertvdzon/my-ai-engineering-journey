package nl.robbertvdzon.hkh.zoek.speed

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.route.GraphFact

// Een zoekmachine of de graph is klaar. De tijd is gemeten vanaf het begin van de zoekactie.
data class SearchEvent(val source: String, val elapsedMs: Double, val results: List<SearchResult>, val facts: List<GraphFact>)

fun interface SearchEventListener {
    // Wordt aangeroepen op de thread van de zoekmachine zodra die klaar is; dus mogelijk van meerdere threads tegelijk.
    fun onEvent(event: SearchEvent)
}

data class ProgressiveOutcome(
    // De samengevoegde (RRF) resultaten van alle zoekmachines.
    val results: List<SearchResult>,
    val facts: List<GraphFact>,
    val events: List<SearchEvent>,
    // Tijd tot de eerste zoekmachine met resultaten klaar is.
    val timeToFirstResultMs: Double,
    // Tijd tot het eerste onderbouwde feit uit de graph (null: geen feit gevonden).
    val timeToFirstFactMs: Double?,
    // Tijd tot de laatste zoekmachine klaar is.
    val timeToAllResultsMs: Double,
    // Tot en met het samenvoegen van de resultaten. Een antwoord van een taalmodel komt daar nog bij (niet gemeten).
    val totalMs: Double,
)

// Laat onafhankelijke zoekmachines tegelijk zoeken en meldt elk resultaat zodra het binnen is.
interface ProgressiveSearch {
    fun search(query: SearchQuery, listener: SearchEventListener = SearchEventListener { }): ProgressiveOutcome
}
