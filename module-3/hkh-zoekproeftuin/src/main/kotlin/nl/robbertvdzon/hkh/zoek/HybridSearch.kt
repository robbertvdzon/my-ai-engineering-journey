package nl.robbertvdzon.hkh.zoek

// Een document in de gecombineerde ranglijst: de RRF-score staat in result.score,
// ranks geeft per zoekmachine de positie (vanaf 1). Een zoekmachine die het document niet vond, ontbreekt.
data class HybridHit(
    val result: SearchResult,
    val ranks: Map<String, Int>,
)

// Alles wat een hybride zoekactie opleverde: de gecombineerde lijst en de lijst van elke zoekmachine
// (maximaal het aantal kandidaten), voor de interactieve weergave.
data class HybridOutcome(
    val hits: List<HybridHit>,
    val componentResults: Map<String, List<SearchResult>>,
)

// Een zoekmachine die meerdere zoekmachines combineert en laat zien hoe het resultaat tot stand kwam.
interface HybridSearch : SearchEngine {
    fun searchDetailed(query: SearchQuery): HybridOutcome
}
