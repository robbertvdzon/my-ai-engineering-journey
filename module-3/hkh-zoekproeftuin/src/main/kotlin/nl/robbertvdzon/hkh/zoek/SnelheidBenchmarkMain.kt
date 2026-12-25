package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion
import nl.robbertvdzon.hkh.zoek.cache.impl.CachingEmbeddingService
import nl.robbertvdzon.hkh.zoek.cache.impl.CachingSearchEngine
import nl.robbertvdzon.hkh.zoek.cache.impl.PostgresIndexVersionProvider
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphDocumentSearchEngine
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.HnswVectorSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.HybridSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.createHybridSearch
import nl.robbertvdzon.hkh.zoek.impl.createOptimizedHybridSearch
import nl.robbertvdzon.hkh.zoek.route.impl.GraphServiceFactFinder
import nl.robbertvdzon.hkh.zoek.route.impl.RoutedSearchService
import nl.robbertvdzon.hkh.zoek.route.impl.RuleBasedQueryRouter
import nl.robbertvdzon.hkh.zoek.route.loadRouterSettings
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.speed.EngineMeasurement
import nl.robbertvdzon.hkh.zoek.speed.loadSpeedQuestions
import nl.robbertvdzon.hkh.zoek.speed.measureEngine
import nl.robbertvdzon.hkh.zoek.testset.impl.FileProefsetLoader
import nl.robbertvdzon.hkh.zoek.vector.loadHnswSettings
import java.util.Locale

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 1) = String.format(NL, "%.${d}f", v)
private fun header() { println("| Variant | Recall@10 | Precision@10 | Eerste is goed | Gem. tijd | p95 |"); println("|---|---:|---:|---:|---:|---:|") }
private fun print(m: EngineMeasurement) = println("| ${m.name} | ${f(m.recallAt10, 3)} | ${f(m.precisionAt10, 3)} | ${f(m.hitAt1, 2)} | ${f(m.meanMs)} ms | ${f(m.p95Ms)} ms |")

// R9p stap 6: de vergelijkingstabel op het hele archief (19.985 records, 53 vragen met gouden bronnen), plus de graph-specifieke
// vergelijking op de pool van 104 geanalyseerde artikelen. Geen modelaanroepen; alle tijden zijn zonder taalmodel.
fun main() {
    val props = loadProperties("/zoekproeftuin.properties")
    val schema = props.setting("speed.schema")
    val hybridSettings = loadHybridSettings()
    val graphSettings = loadGraphSettings()
    val hnsw = loadHnswSettings()
    val fuzzyMax = props.setting("fuzzy.maximum.documenten").toInt()
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val questions = loadSpeedQuestions(database, schema).questions
        val embedding = createEmbeddingService(loadEmbeddingSettings())
        val graph = GraphComponents(graphSettings, database)
        val proefDocuments = FileProefsetLoader(loadArchiveSettings(), loadAnalysisSettings()).load().map { it.document }.associateBy { it.id }
        val variant = graphSettings.hybridVariant

        val exact = VectorSearchEngine(database, embedding, schema = schema, limit = 50)
        val hnswEngine = HnswVectorSearchEngine(database, embedding, hnsw.dimensions, hnsw.efSearch, schema = schema, limit = 50)
        val original = createHybridSearch(variant, hybridSettings, database, embedding, schema)
        val optimized = createOptimizedHybridSearch(variant, hybridSettings, database, embedding, schema, hnsw, fuzzyMax)
        val graphEngine = GraphDocumentSearchEngine(graph.service, graph.linker, proefDocuments, name = "Graph")
        val withGraph = HybridSearchEngine(
            listOf(HybridComponent("hybrid", optimized, 1.0), HybridComponent("graph", graphEngine, graphSettings.searchWeight)),
            hybridSettings.rrfK, hybridSettings.candidates, "Hybrid geoptimaliseerd + graph",
        )
        val router = RoutedSearchService(RuleBasedQueryRouter(loadRouterSettings()), GraphServiceFactFinder(graph.service, graph.linker), optimized, database, schema)
        val cachedEmbedding = CachingEmbeddingService(embedding)
        val cachedHybrid = CachingSearchEngine(
            createOptimizedHybridSearch(variant, hybridSettings, database, cachedEmbedding, schema, hnsw, fuzzyMax),
            PostgresIndexVersionProvider(database, schema, props.setting("cache.index.ttl.ms").toLong()),
        )

        println("Hele archief: ${questions.size} vragen met gouden bronnen, hybride variant $variant, HNSW ef_search=${hnsw.efSearch}.\n")
        header()
        print(measureEngine("Exact vectorzoeken", questions) { exact.search(it.query) })
        print(measureEngine("HNSW vectorzoeken", questions) { hnswEngine.search(it.query) })
        print(measureEngine("Hybrid origineel (exact vector, fuzzy zonder index)", questions, repeats = 2) { original.search(it.query) })
        print(measureEngine("Hybrid geoptimaliseerd (HNSW, fuzzy met index)", questions) { optimized.search(it.query) })
        print(measureEngine("Hybrid geoptimaliseerd + graph", questions) { withGraph.search(it.query) })
        print(measureEngine("Hybrid geoptimaliseerd + router", questions) { router.answer(it.query).results })
        print(measureEngine("Hybrid geoptimaliseerd, tweede keer (cache)", questions) { cachedHybrid.search(it.query) }.also { })

        // Graph-specifiek: de pool van 104 artikelen in schema proef, alleen de vragen waarvan alle bronnen daar staan.
        val poolQuestions = loadSpeedQuestions(database, "proef").questions
        println("\nGraph-specifiek: pool van ${proefDocuments.size} artikelen, ${poolQuestions.size} vragen.\n")
        val poolOriginal = createHybridSearch(variant, hybridSettings, database, embedding, "proef")
        val poolGraph = HybridSearchEngine(
            listOf(HybridComponent("hybrid", poolOriginal, 1.0), HybridComponent("graph", graphEngine, graphSettings.searchWeight)),
            hybridSettings.rrfK, hybridSettings.candidates, "Hybrid + graph",
        )
        val poolRouter = RoutedSearchService(RuleBasedQueryRouter(loadRouterSettings()), GraphServiceFactFinder(graph.service, graph.linker), poolOriginal, database, "proef")
        header()
        print(measureEngine("Hybrid $variant (R5p)", poolQuestions) { poolOriginal.search(it.query) })
        print(measureEngine("Hybrid + graph", poolQuestions) { poolGraph.search(it.query) })
        print(measureEngine("Alleen graph", poolQuestions) { graphEngine.search(it.query) })
        print(measureEngine("Router", poolQuestions) { poolRouter.answer(it.query).results })
    }
}
