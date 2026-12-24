package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvReferenceQuestionLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.benchmark.CutoffSummary
import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport
import nl.robbertvdzon.hkh.zoek.benchmark.impl.BenchmarkService
import nl.robbertvdzon.hkh.zoek.benchmark.impl.CutoffComparisonPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.CutoffSummaryService
import nl.robbertvdzon.hkh.zoek.benchmark.impl.PositionPrinter
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.HybridVariant
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.HybridSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresTrigramSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.RerankingSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.WeightedRanking
import nl.robbertvdzon.hkh.zoek.impl.reciprocalRankFusion
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.rerank.impl.LlamaServerReranker
import nl.robbertvdzon.hkh.zoek.rerank.loadRerankSettings
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexer

private val CUTOFFS = listOf(3, 10, 50, CutoffSummary.ALL_RESULTS)

// R5p: vergelijkt FTS, fuzzy en vectorzoeken met vier hybride varianten (RRF) en met reranking.
// Welk deel van het archief: ZOEK_SELECTIE_PER_COLLECTIE en ZOEK_BRON_SCHEMA (zie README).
// Vereist: start-database.sh, Ollama met bge-m3 en voor het laatste deel start-reranker.sh.
fun main() {
    selfCheckReciprocalRankFusion()

    val archive = loadArchiveSettings()
    val documents = TsvArchiveLoader(archive).load()
    val questions = TsvReferenceQuestionLoader(archive).load()
    val hybrid = loadHybridSettings()
    println("Geladen: ${documents.size} documenten, ${questions.size} referentievragen, schema '${archive.schema}'.\n")

    val embeddingService = createEmbeddingService(loadEmbeddingSettings())
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        PostgresSearchIndexer(database).build(
            SearchIndexSettings(schema = archive.schema, textSearchConfig = "dutch", normalizer = NoNormalization()),
            documents,
        )
        val vectors = PostgresVectorIndexer(database, embeddingService).build(archive.schema, documents)
        println("Vectoren (${embeddingService.model}): ${vectors.embedded} berekend, ${vectors.reused} hergebruikt.\n")

        val fts = PostgresSearchEngine(database, schema = archive.schema)
        val fuzzy = PostgresTrigramSearchEngine(database, schema = archive.schema)
        val vector = VectorSearchEngine(database, embeddingService, schema = archive.schema, limit = hybrid.candidates)
        val byLabel = mapOf("fts" to fts, "fuzzy" to fuzzy, "vector" to vector)

        val benchmark = BenchmarkService()
        val summarizer = CutoffSummaryService()
        val reportsPerEngine = linkedMapOf<String, List<QuestionReport>>()
        val summaries = mutableListOf<CutoffSummary>()

        fun measure(engine: SearchEngine) {
            val reports = benchmark.run(engine, questions)
            reportsPerEngine[engine.name] = reports
            summaries += summarizer.summarize(engine.name, reports, CUTOFFS)
        }

        // Eerst de losse zoekmachines, dan de vier varianten.
        listOf(KeywordSearchEngine(documents), fts, fuzzy, vector).forEach { measure(it) }
        val hybridEngines = hybrid.variants.associateWith { variant -> hybridEngine(variant, byLabel, hybrid.rrfK, hybrid.candidates) }
        hybridEngines.values.forEach { measure(it) }

        println("=== Zoekmachines en hybride varianten (RRF k=${hybrid.rrfK}, ${hybrid.candidates} kandidaten per zoekmachine) ===\n")
        println(CutoffComparisonPrinter(CUTOFFS).format(summaries))

        // Reranker op de variant met de beste Recall@10, bij gelijke stand de beste Recall@50.
        val chosen = hybrid.variants.maxWith(
            compareBy<HybridVariant> { v -> summaries.first { it.engineName == hybridEngines.getValue(v).name }.recallAt.getValue(10) }
                .thenBy { v -> summaries.first { it.engineName == hybridEngines.getValue(v).name }.recallAt.getValue(50) }
                .thenBy { v -> summaries.first { it.engineName == hybridEngines.getValue(v).name }.recallAt.getValue(3) },
        )
        println("\nGekozen voor reranking: variant ${chosen.id} (${chosen.description}), op Recall@10, dan Recall@50, dan Recall@3.\n")
        val rerankSettings = loadRerankSettings()
        val reranked = try {
            RerankingSearchEngine(hybridEngines.getValue(chosen), LlamaServerReranker(rerankSettings), hybrid.candidates).also { measure(it) }
        } catch (e: java.io.IOException) {
            println("Reranker niet bereikbaar op ${rerankSettings.url} (start start-reranker.sh): ${e.message}\n")
            null
        }

        if (reranked != null) {
            val before = hybridEngines.getValue(chosen).name
            println("=== Voor en na reranking (top 3 / top 10 / top 50 / alle) ===\n")
            println(CutoffComparisonPrinter(CUTOFFS).format(summaries.filter { it.engineName == before || it.engineName == reranked.name }))
        }

        println("\n=== Positie van elke vereiste bron per zoekmachine (– = niet teruggegeven) ===\n")
        println(PositionPrinter().format(reportsPerEngine))
    }
}

private fun hybridEngine(variant: HybridVariant, engines: Map<String, SearchEngine>, rrfK: Int, candidates: Int): HybridSearchEngine {
    val components = variant.weights.map { (label, weight) ->
        HybridComponent(label, engines[label] ?: error("Onbekende zoekmachine '$label' in variant ${variant.id}"), weight)
    }
    val weights = variant.weights.entries.joinToString(", ") { "${it.key} ${it.value.toString().removeSuffix(".0")}" }
    return HybridSearchEngine(components, rrfK, candidates, "Hybrid ${variant.id} — ${variant.description} ($weights)")
}

// Het voorbeeld uit de les (R5a): A staat bij full-text op 1 en bij vector op 2, enzovoort.
private fun selfCheckReciprocalRankFusion() {
    fun result(id: String) = SearchResult(Document(id, id, "", id), 0.0)
    val fused = reciprocalRankFusion(
        listOf(
            WeightedRanking("fts", 1.0, listOf("A", "B", "D").map(::result)),
            WeightedRanking("vector", 1.0, listOf("C", "A", "E").map(::result)),
        ),
        60,
    )
    val expected = listOf("A" to 0.03252, "C" to 0.01639, "B" to 0.01613, "D" to 0.01587, "E" to 0.01587)
    check(fused.map { it.result.document.id to Math.round(it.result.score * 100000) / 100000.0 } == expected) { "RRF wijkt af van de les: $fused" }
    println("Zelfcontrole RRF: scores komen overeen met het voorbeeld uit de les.\n")
}
