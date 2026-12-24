package nl.robbertvdzon.hkh.zoek

// Elke zoektechniek in module 3 implementeert dit. De benchmark kent alleen deze interface.
interface SearchEngine {
    // Gerangschikt, beste eerst. Een lege lijst betekent: niets gevonden.
    fun search(query: SearchQuery): List<SearchResult>
}
