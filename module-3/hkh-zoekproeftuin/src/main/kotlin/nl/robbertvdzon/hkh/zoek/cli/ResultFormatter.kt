package nl.robbertvdzon.hkh.zoek.cli

import nl.robbertvdzon.hkh.zoek.SearchResult

interface ResultFormatter {
    fun format(engineName: String, results: List<SearchResult>, totalFound: Int, timeMs: Double): String
}
