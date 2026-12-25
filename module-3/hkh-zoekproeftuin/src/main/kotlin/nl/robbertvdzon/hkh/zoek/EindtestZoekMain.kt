package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.cli.impl.StopwordTermExtractor
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.eindtest.EindtestQuestion
import nl.robbertvdzon.hkh.zoek.eindtest.QuestionType
import nl.robbertvdzon.hkh.zoek.eindtest.impl.TsvEindtestLoader
import nl.robbertvdzon.hkh.zoek.eindtest.scoreRetrieval
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphDocumentSearchEngine
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.impl.HnswVectorSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.HybridSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.createOptimizedHybridSearch
import nl.robbertvdzon.hkh.zoek.route.impl.GraphServiceFactFinder
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.speed.impl.ParallelProgressiveSearch
import nl.robbertvdzon.hkh.zoek.speed.measureEngine
import nl.robbertvdzon.hkh.zoek.testset.impl.FileProefsetLoader
import nl.robbertvdzon.hkh.zoek.vector.loadHnswSettings
import java.util.Locale

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 2) = String.format(NL, "%.${d}f", v)

// R10p stap 2: vijf zoekstrategieën op het hele archief met de onafhankelijke eindtest. De instellingen zijn vooraf vastgelegd in
// zoekproeftuin.properties (hybride variant, HNSW ef_search, fuzzy-grenzen, graph-gewicht) en na het zien van deze resultaten niet aangepast.
fun main() {
    val props = loadProperties("/zoekproeftuin.properties")
    val schema = props.setting("speed.schema")
    val hybridSettings = loadHybridSettings()
    val graphSettings = loadGraphSettings()
    val hnsw = loadHnswSettings()
    val archive = loadArchiveSettings()
    val all = TsvEindtestLoader(archive, StopwordTermExtractor(graphSettings.stopwords)).load()
    val questions = all.filter { it.hasSources }
    println("Eindtest: ${all.size} vragen, ${questions.size} met bronnen (${all.groupingBy { it.type }.eachCount()}).")

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val embedding = createEmbeddingService(loadEmbeddingSettings())
        val graph = GraphComponents(graphSettings, database)
        val proefDocuments = FileProefsetLoader(archive, loadAnalysisSettings()).load().map { it.document }.associateBy { it.id }
        val variant = graphSettings.hybridVariant
        val rare = props.setting("fuzzy.maximum.documenten").toInt()

        val fullText = PostgresSearchEngine(database, schema = schema, name = "Full-text search")
        val vector = HnswVectorSearchEngine(database, embedding, hnsw.dimensions, hnsw.efSearch, schema = schema, limit = hybridSettings.candidates, name = "Vector search (HNSW)")
        val optimized = createOptimizedHybridSearch(variant, hybridSettings, database, embedding, schema, hnsw, rare)
        val selective = createOptimizedHybridSearch(variant, hybridSettings, database, embedding, schema, hnsw, 0)
        val graphEngine = GraphDocumentSearchEngine(graph.service, graph.linker, proefDocuments, name = "Graph")
        val withGraph = HybridSearchEngine(
            listOf(HybridComponent("hybrid", selective, 1.0), HybridComponent("graph", graphEngine, graphSettings.searchWeight)),
            hybridSettings.rrfK, hybridSettings.candidates, "Hybrid met selectieve fuzzy + graph",
        )
        val engines = listOf<Pair<String, SearchEngine>>(
            "Full-text search" to fullText,
            "Vector search (HNSW)" to vector,
            "Hybrid geoptimaliseerd (fuzzy op termen < $rare documenten)" to optimized,
            "Hybrid met selectieve fuzzy (alleen termen zonder full-text treffer)" to selective,
            "Hybrid selectief + graph" to withGraph,
        )

        val reference = questions.map { it.asReferenceQuestion() }
        val measurements = engines.map { (name, engine) -> measureEngine(name, reference) { engine.search(it.query) } }
        fun scores(m: nl.robbertvdzon.hkh.zoek.speed.EngineMeasurement, filter: (EindtestQuestion) -> Boolean) =
            questions.indices.filter { filter(questions[it]) }.map { scoreRetrieval(questions[it].requiredSourceIds, m.resultsPerQuestion[it].map { r -> r.document.id }) }

        fun table(title: String, filter: (EindtestQuestion) -> Boolean) {
            val n = questions.count(filter)
            if (n == 0) return
            println("\n$title ($n vragen)")
            println("| Strategie | Recall@10 | Precision@10 | nDCG@10 | Eerste goed | MRR | Gem. tijd | p95 |")
            println("|---|---:|---:|---:|---:|---:|---:|---:|")
            measurements.forEach { m ->
                val s = scores(m, filter)
                val idx = questions.indices.filter { filter(questions[it]) }
                val times = idx.map { m.millisPerQuestion[it] }.sorted()
                println("| ${m.name} | ${f(s.map { it.recallAt10 }.average())} | ${f(s.map { it.precisionAt10 }.average())} | ${f(s.map { it.ndcgAt10 }.average())} | ${f(s.map { if (it.firstIsRelevant) 1.0 else 0.0 }.average())} | ${f(s.map { it.reciprocalRank }.average())} | ${f(times.average(), 1)} ms | ${f(times[(times.size * 0.95).toInt().coerceAtMost(times.size - 1)], 1)} ms |")
            }
        }
        table("Alle vragen met bronnen") { true }
        QuestionType.entries.forEach { type -> table("Type $type") { it.type == type } }
        table("RELATIE-vragen waarvan een bron in de graph (104 artikelen) staat") { it.type == QuestionType.RELATIE && it.graphCovered }
        table("RELATIE-vragen buiten de graph") { it.type == QuestionType.RELATIE && !it.graphCovered }

        // De acceptatiecriteria uit R10b: eerste zoekresultaat en eerste onderbouwd feit, p95, op de gekozen strategie.
        val finder = GraphServiceFactFinder(graph.service, graph.linker)
        val weights = hybridSettings.variant(variant).weights
        val components = weights.filter { it.value > 0 }.map { (label, weight) ->
            HybridComponent(label, mapOf("fts" to fullText, "vector" to vector, "fuzzy" to nl.robbertvdzon.hkh.zoek.impl.IndexedTrigramSearchEngine(database, schema = schema, limit = hybridSettings.candidates, maxDocumentsPerTerm = 0)).getValue(label), weight)
        }
        val progressive = ParallelProgressiveSearch(components, finder, hybridSettings.rrfK, hybridSettings.candidates)
        all.take(8).forEach { progressive.search(it.query) }
        val outcomes = List(3) { all.map { progressive.search(it.query) } }.flatten()
        fun p95(values: List<Double>) = values.sorted().let { it[(it.size * 0.95).toInt().coerceAtMost(it.size - 1)] }
        val facts = outcomes.mapNotNull { it.timeToFirstFactMs }
        println("\nTijden van de selectieve hybrid, alle ${all.size} vragen, tegelijk zoeken:")
        println("  eerste zoekresultaat: gem. ${f(outcomes.map { it.timeToFirstResultMs }.average(), 1)} ms, p95 ${f(p95(outcomes.map { it.timeToFirstResultMs }), 1)} ms")
        println("  eerste onderbouwd feit: gem. ${f(facts.average(), 1)} ms, p95 ${f(p95(facts), 1)} ms, bij ${f(facts.size * 100.0 / outcomes.size, 0)}% van de vragen")
        println("  alle resultaten: gem. ${f(outcomes.map { it.totalMs }.average(), 1)} ms, p95 ${f(p95(outcomes.map { it.totalMs }), 1)} ms")
    }
}
