package nl.robbertvdzon.hkh.zoek

// Beoordeelt kandidaten opnieuw, nu met de vraag en het document samen. Geeft dezelfde resultaten terug in een
// nieuwe volgorde (beste eerst); de score is die van de reranker en niet vergelijkbaar met de score ervoor.
interface Reranker {
    val name: String

    fun rerank(vraag: String, results: List<SearchResult>): List<SearchResult>
}
