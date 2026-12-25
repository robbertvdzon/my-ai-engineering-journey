package nl.robbertvdzon.hkh.zoek.graph

import nl.robbertvdzon.hkh.zoek.SearchQuery

// Een naam uit de vraag die bij een entiteit hoort.
data class LinkedEntity(
    // De woorden uit de vraag waarmee de entiteit gevonden is.
    val phrase: String,
    val match: EntityMatch,
)

// Zoekt in een vraag de namen van entiteiten uit de graph.
interface QueryEntityLinker {
    fun link(query: SearchQuery): List<LinkedEntity>
}
