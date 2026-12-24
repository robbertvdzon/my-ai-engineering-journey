package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.benchmark.Benchmark
import nl.robbertvdzon.hkh.zoek.benchmark.Summarizer
import nl.robbertvdzon.hkh.zoek.benchmark.impl.BenchmarkService
import nl.robbertvdzon.hkh.zoek.benchmark.impl.ComparisonPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.ReportPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.SummaryService
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.testdata.fictionalDocuments
import nl.robbertvdzon.hkh.zoek.testdata.referenceQuestions
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexer

// Het eerste doel: Recall@k en Precision@k meten, voor elke zoekmachine op dezelfde vijf vragen.
private const val CUTOFF = 3

// Vergelijkt trefwoordzoeken, PostgreSQL en vectorzoeken op F1–F4. Eerst de database starten met start-database.sh
// en zorgen dat Ollama draait met het embedding-model uit zoekproeftuin.properties.
fun main() {
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        PostgresSearchIndexer(database).build(
            SearchIndexSettings(schema = "public", textSearchConfig = "dutch", normalizer = NoNormalization()),
            fictionalDocuments,
        )
        val embeddingService = createEmbeddingService(loadEmbeddingSettings())
        PostgresVectorIndexer(database, embeddingService).build("public", fictionalDocuments)

        // Een nieuwe zoektechniek toevoegen is een regel erbij in deze lijst.
        val engines: List<SearchEngine> = listOf(
            KeywordSearchEngine(fictionalDocuments),
            PostgresSearchEngine(database),
            VectorSearchEngine(database, embeddingService),
        )

        val benchmark: Benchmark = BenchmarkService()
        val summarizer: Summarizer = SummaryService()
        val printer = ReportPrinter()

        val summaries = engines.map { engine ->
            val reports = benchmark.run(engine, referenceQuestions)
            println("=== ${engine.name} ===\n")
            println(printer.format(reports))
            println()
            summarizer.summarize(engine.name, reports, CUTOFF)
        }

        println(ComparisonPrinter(CUTOFF).format(summaries))
    }
}
