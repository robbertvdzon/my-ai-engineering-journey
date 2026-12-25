package nl.robbertvdzon.hkh.zoek.route.impl

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.graph.KnowledgeGraphService
import nl.robbertvdzon.hkh.zoek.graph.QueryEntityLinker
import nl.robbertvdzon.hkh.zoek.graph.Relation
import nl.robbertvdzon.hkh.zoek.route.GraphFact
import nl.robbertvdzon.hkh.zoek.route.GraphFactFinder

class GraphServiceFactFinder(
    private val graph: KnowledgeGraphService,
    private val linker: QueryEntityLinker,
    private val maxFacts: Int = 20,
) : GraphFactFinder {

    override fun findFacts(query: SearchQuery): List<GraphFact> {
        val entities = linker.link(query).map { it.match.entity }.distinctBy { it.id }.take(2)
        return entities.flatMap { graph.findRelations(it.id) }.distinctBy { it.id }.take(maxFacts).map(::toFact)
    }

    // Een naam uit de vraag kan bij meerdere entiteiten horen (twee personen "J. Veld"). Dan probeert deze functie alle combinaties
    // van entiteiten uit verschillende namen en geeft het kortste pad terug dat bestaat.
    override fun findConnection(query: SearchQuery): List<GraphFact> {
        val byPhrase = linker.link(query).groupBy { it.phrase }.values.map { group -> group.map { it.match.entity }.distinctBy { it.id } }
        val paths = mutableListOf<List<Relation>>()
        for (i in byPhrase.indices) for (j in i + 1 until byPhrase.size) {
            for (a in byPhrase[i]) for (b in byPhrase[j]) if (a.id != b.id) graph.findPath(a.id, b.id, MAX_PATH).takeIf { it.isNotEmpty() }?.let { paths += it }
        }
        return paths.minByOrNull { it.size }.orEmpty().map(::toFact)
    }

    private fun toFact(relation: Relation): GraphFact {
        val subject = graph.getEntity(relation.subjectId)?.name ?: relation.subjectId
        val obj = relation.objectEntityId?.let { graph.getEntity(it)?.name } ?: relation.objectValue.orEmpty()
        val evidence = graph.findEvidence(relation.id)
        val year = relation.year?.let { " ($it)" }.orEmpty()
        return GraphFact("$subject — ${relation.relationText} — $obj$year", relation.id, evidence.map { it.documentId }.distinct(), evidence.firstOrNull()?.evidence.orEmpty())
    }

    private companion object { const val MAX_PATH = 3 }
}
