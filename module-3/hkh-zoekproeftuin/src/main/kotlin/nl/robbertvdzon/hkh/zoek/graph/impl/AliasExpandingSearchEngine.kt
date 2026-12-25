package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.graph.KnowledgeGraphService
import nl.robbertvdzon.hkh.zoek.graph.QueryEntityLinker
import nl.robbertvdzon.hkh.zoek.impl.WeightedRanking
import nl.robbertvdzon.hkh.zoek.impl.reciprocalRankFusion

// Voert de oorspronkelijke vraag uit en daarnaast een zoekopdracht voor elke andere naam van de entiteiten in de vraag
// (volledige naam, bijnamen, andere schrijfwijzen). De lijsten worden met RRF samengevoegd; de oorspronkelijke vraag weegt 1,
// elke alternatieve naam `aliasWeight`.
class AliasExpandingSearchEngine(
    private val base: SearchEngine,
    private val graph: KnowledgeGraphService,
    private val linker: QueryEntityLinker,
    private val normalizer: NameNormalizer,
    private val aliasWeight: Double = 0.5,
    private val rrfK: Int = 60,
    private val limit: Int = 50,
    override val name: String = "${base.name} + alias",
) : SearchEngine {

    override fun search(query: SearchQuery): List<SearchResult> {
        val original = base.search(query)
        val asked = normalizer.key(query.vraag)
        // Alleen bij een volledige naam: bij alleen een achternaam is niet te zeggen welke van de personen bedoeld is.
        val alternatives = linker.link(query).filter { it.match.score >= 1.0 }.flatMap { linked ->
            val entity = linked.match.entity
            (listOf(entity.name) + graph.findAliases(entity.id).map { it.alias })
                .filter { normalizer.key(it) != normalizer.key(linked.phrase) && normalizer.key(it) != asked }
        }.distinctBy { normalizer.key(it) }
        if (alternatives.isEmpty()) return original

        val rankings = mutableListOf(WeightedRanking("vraag", 1.0, original))
        alternatives.forEach { alternative ->
            rankings += WeightedRanking(alternative, aliasWeight, base.search(SearchQuery(alternative, alternative.split(' ').filter { it.isNotBlank() })))
        }
        return reciprocalRankFusion(rankings, rrfK).map { it.result }.take(limit)
    }
}
