package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvReferenceQuestionLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.benchmark.impl.BenchmarkService
import nl.robbertvdzon.hkh.zoek.benchmark.impl.ComparisonPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.ReportPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.SummaryService
import nl.robbertvdzon.hkh.zoek.chunk.ChunkIndexReport
import nl.robbertvdzon.hkh.zoek.chunk.impl.PostgresChunkVectorIndexer
import nl.robbertvdzon.hkh.zoek.chunk.impl.WordChunkingService
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.impl.ChunkVectorSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexer
import java.util.Locale

private const val CUTOFF = 3
private val DUTCH = Locale.forLanguageTag("nl-NL")

private data class Variant(val chunkSize: Int, val overlap: Int) {
    val key = "w${chunkSize}o$overlap"
    val label = "$chunkSize woorden / $overlap overlap"
}

// R4p: vergelijkt vectorzoeken op hele documenten (variant A) met vectorzoeken op fragmenten (varianten uit de config),
// naast trefwoorden en PostgreSQL. Selectie en schema zijn net als bij EchteDataMain te kiezen met
// ZOEK_SELECTIE_PER_COLLECTIE en ZOEK_BRON_SCHEMA.
fun main() {
    val archive = loadArchiveSettings()
    val documents = TsvArchiveLoader(archive).load()
    val questions = TsvReferenceQuestionLoader(archive).load()
    val variants = loadProperties("/zoekproeftuin.properties").setting("chunking.varianten").split(",").map {
        val (size, overlap) = it.trim().split(":").map(String::toInt)
        Variant(size, overlap)
    }
    val chunker = WordChunkingService()
    println("Geladen: ${documents.size} documenten, ${questions.size} referentievragen. Schema: ${archive.schema}\n")
    printLengthDistribution(documents, variants.map { it.chunkSize })
    checkOverlap(documents, chunker, variants)

    val embeddingService = createEmbeddingService(loadEmbeddingSettings())
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        PostgresSearchIndexer(database).build(
            SearchIndexSettings(schema = archive.schema, textSearchConfig = "dutch", normalizer = NoNormalization()),
            documents,
        )
        val documentReport = PostgresVectorIndexer(database, embeddingService).build(archive.schema, documents)

        val chunkIndexer = PostgresChunkVectorIndexer(database, embeddingService, chunker)
        val chunkReports = variants.map { it to chunkIndexer.build(archive.schema, it.key, documents, it.chunkSize, it.overlap) }
        printIndexTable(documentReport.embedded + documentReport.reused, documentReport.embedSeconds, chunkReports)

        val engines: List<SearchEngine> = listOf(
            KeywordSearchEngine(documents),
            PostgresSearchEngine(database, schema = archive.schema),
            VectorSearchEngine(database, embeddingService, schema = archive.schema, name = "A: pgvector, volledig document"),
        ) + variants.mapIndexed { index, variant ->
            ChunkVectorSearchEngine(
                database, embeddingService, variant.key, schema = archive.schema,
                name = "${'B' + index}: pgvector, ${variant.label}",
            )
        }

        val printer = ReportPrinter()
        val summaries = engines.map { engine ->
            val reports = BenchmarkService().run(engine, questions)
            if (engine is ChunkVectorSearchEngine) {
                println("=== ${engine.name} ===\n")
                println(printer.format(reports.map { it.copy(results = it.results.take(CUTOFF)) }))
                println()
            }
            SummaryService().summarize(engine.name, reports, CUTOFF)
        }
        println(ComparisonPrinter(CUTOFF).format(summaries))
    }
}

private fun wordCount(text: String) = Regex("\\S+").findAll(text).count()

// Hoeveel documenten zijn langer dan een chunkgrootte? Alleen die worden daadwerkelijk gesplitst.
private fun printLengthDistribution(documents: List<Document>, sizes: List<Int>) {
    val counts = documents.map { wordCount(it.tekst) }.sorted()
    fun percentile(p: Int) = counts[(counts.size - 1) * p / 100]
    println("Lengte in woorden: mediaan ${percentile(50)}, 90e percentiel ${percentile(90)}, 99e percentiel ${percentile(99)}, maximum ${counts.last()}")
    sizes.forEach { size -> println("  Langer dan $size woorden: ${counts.count { it > size }} van ${counts.size} documenten") }
    println()
}

// Controle van de chunker op de echte data: opvolgende fragmenten delen precies `overlap` woorden en elk woord komt voor.
private fun checkOverlap(documents: List<Document>, chunker: WordChunkingService, variants: List<Variant>) {
    variants.forEach { variant ->
        var checked = 0
        documents.forEach { document ->
            val chunks = chunker.chunk(document, variant.chunkSize, variant.overlap)
            val words = chunks.map { Regex("\\S+").findAll(it.tekst).map { m -> m.value }.toList() }
            words.zipWithNext().forEach { (a, b) ->
                check(a.takeLast(variant.overlap) == b.take(variant.overlap)) { "Overlap klopt niet in ${document.id}" }
                checked++
            }
            check(words.first().first() == Regex("\\S+").find(document.tekst)!!.value) { "Begin klopt niet in ${document.id}" }
            check(words.last().last() == Regex("\\S+").findAll(document.tekst).last().value) { "Einde klopt niet in ${document.id}" }
        }
        println("Controle ${variant.label}: $checked fragmentovergangen kloppen.")
    }
    println()
}

private fun printIndexTable(documentEmbeddings: Int, documentSeconds: Double, reports: List<Pair<Variant, ChunkIndexReport>>) {
    fun mb(bytes: Long) = String.format(DUTCH, "%.1f", bytes / 1_000_000.0)
    println("| Variant | Embeddings | Gesplitste documenten | Nieuw berekend | Indexeertijd (nieuw) | Opslag |")
    println("|---|---:|---:|---:|---:|---:|")
    println("| A: volledig document | $documentEmbeddings | 0 | (eerder opgeslagen) | ${String.format(DUTCH, "%.1f", documentSeconds)} s | (document_embeddings) |")
    reports.forEach { (variant, r) ->
        println("| ${variant.label} | ${r.chunks} | ${r.splitDocuments} | ${r.embedded} | ${String.format(DUTCH, "%.1f", r.embedSeconds)} s | ${mb(r.storageBytes)} MB |")
    }
    println("Indexeertijd telt alleen nieuw berekende vectoren; hergebruikte vectoren kosten geen tijd.\n")
}
