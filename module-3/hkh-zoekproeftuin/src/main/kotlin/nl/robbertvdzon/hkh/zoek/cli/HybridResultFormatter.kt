package nl.robbertvdzon.hkh.zoek.cli

import nl.robbertvdzon.hkh.zoek.HybridHit
import nl.robbertvdzon.hkh.zoek.SearchResult

interface HybridResultFormatter {
    // De gecombineerde lijst: RRF-score en de positie bij elke zoekmachine.
    fun formatHybrid(title: String, hits: List<HybridHit>, limit: Int, timeMs: Double): String

    // De lijst na reranking, met de positie in de lijst ervoor.
    fun formatReranked(title: String, before: List<SearchResult>, after: List<SearchResult>, limit: Int, timeMs: Double): String

    // De brontekst van één resultaat, zoals die in het archief staat.
    fun formatSource(number: Int, result: SearchResult): String
}
