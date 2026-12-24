package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvReferenceQuestionLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.benchmark.impl.BenchmarkService
import nl.robbertvdzon.hkh.zoek.benchmark.impl.ComparisonPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.ReportPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.SummaryService
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexer
import java.util.Locale

private const val CUTOFF = 3

// Vergelijkt de drie zoekmachines op de vaste selectie uit het echte archief (700 records) met de referentievragen
// uit bronmateriaal/referentievragen.tsv. Vereist: start-database.sh en een draaiende Ollama met het embedding-model.
fun main() {
    val archive = loadArchiveSettings()
    val documents = TsvArchiveLoader(archive).load()
    val questions = TsvReferenceQuestionLoader(archive).load()
    println("Geladen: ${documents.size} documenten (${documents.groupingBy { it.id.substringBefore('/') }.eachCount()}), ${questions.size} referentievragen.\n")

    val embeddingService = createEmbeddingService(loadEmbeddingSettings())
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        PostgresSearchIndexer(database).build(
            SearchIndexSettings(schema = archive.schema, textSearchConfig = "dutch", normalizer = NoNormalization()),
            documents,
        )
        val report = PostgresVectorIndexer(database, embeddingService).build(archive.schema, documents)
        println(
            "Vectoren (${embeddingService.model}): ${report.embedded} berekend in " +
                "${String.format(Locale.forLanguageTag("nl-NL"), "%.1f", report.embedSeconds)} s, ${report.reused} hergebruikt uit de database.\n",
        )

        val engines: List<SearchEngine> = listOf(
            KeywordSearchEngine(documents),
            PostgresSearchEngine(database, schema = archive.schema),
            VectorSearchEngine(database, embeddingService, schema = archive.schema),
        )

        val printer = ReportPrinter()
        val summaries = engines.map { engine ->
            val reports = BenchmarkService().run(engine, questions)
            println("=== ${engine.name} ===\n")
            println(printer.format(reports))
            println()
            SummaryService().summarize(engine.name, reports, CUTOFF)
        }
        println(ComparisonPrinter(CUTOFF).format(summaries))
    }
}
