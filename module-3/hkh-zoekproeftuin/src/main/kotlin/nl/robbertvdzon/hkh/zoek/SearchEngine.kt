package nl.robbertvdzon.hkh.zoek

// Elke zoektechniek in module 3 implementeert dit. De benchmark kent alleen deze interface.
interface SearchEngine {
    // Naam voor in de rapporten.
    val name: String

    // Gerangschikt, beste eerst. Een lege lijst betekent: niets gevonden.
    fun search(query: SearchQuery): List<SearchResult>
}
