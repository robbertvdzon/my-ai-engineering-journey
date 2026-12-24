package nl.robbertvdzon.hkh.zoek

data class SearchResult(
    val document: Document,
    val score: Int,
)
