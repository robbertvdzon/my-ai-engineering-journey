package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.graph.KnowledgeGraphService
import nl.robbertvdzon.hkh.zoek.graph.QueryEntityLinker
import kotlin.math.ln

// Zoekt via de graph: de entiteiten in de vraag, en de bronnen waarin die voorkomen. Bronnen van direct verbonden entiteiten
// (één stap) tellen mee met een lager gewicht. Een entiteit die in veel bronnen staat (Heemskerk) weegt per bron minder dan een
// zeldzame naam: gewicht = score / ln(1 + aantal bronnen). Zonder entiteit in de vraag is de lijst leeg.
class GraphDocumentSearchEngine(
    private val graph: KnowledgeGraphService,
    private val linker: QueryEntityLinker,
    private val documents: Map<String, Document>,
    private val neighbourWeight: Double = 0.3,
    // Een gedeeltelijke match (alleen een achternaam) is een zwakker signaal dan een volledige naam.
    private val partialFactor: Double = 0.4,
    private val limit: Int = 50,
    override val name: String = "Graph",
) : SearchEngine {

    override fun search(query: SearchQuery): List<SearchResult> {
        val scores = mutableMapOf<String, Double>()
        linker.link(query).forEach { linked ->
            val entity = linked.match.entity
            val own = graph.findDocuments(entity.id)
            val strength = if (linked.match.score >= 1.0) 1.0 else partialFactor
            val weight = strength / ln(1.0 + own.size)
            own.forEach { scores.merge(it, weight, Double::plus) }
            graph.findConnections(entity.id, 1).forEach { connection ->
                val docs = graph.findDocuments(connection.entity.id)
                val neighbourScore = neighbourWeight * strength / ln(1.0 + docs.size)
                docs.forEach { scores.merge(it, neighbourScore, Double::plus) }
            }
        }
        return scores.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .mapNotNull { (id, score) -> documents[id]?.let { SearchResult(it, score) } }
            .take(limit)
    }
}
