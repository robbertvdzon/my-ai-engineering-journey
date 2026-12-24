package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.cli.impl.StopwordTermExtractor
import nl.robbertvdzon.hkh.zoek.cli.impl.TopResultFormatter
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.OllamaEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexer

private const val NANOS_PER_MS = 1_000_000.0

// Interactief zoeken in de 700 echte records met alle drie de zoekmachines.
// Een vraag intypen is genoeg. Eigen zoektermen voor trefwoorden en PostgreSQL: "vraag | term een; term twee".
// Stoppen: lege regel of "stop".
fun main() {
    val archive = loadArchiveSettings()
    val documents = TsvArchiveLoader(archive).load()
    val config = loadProperties("/zoekproeftuin.properties")
    val extractor = StopwordTermExtractor(config.setting("cli.stopwoorden").split(",").map { it.trim() }.toSet())
    val resultCount = config.setting("cli.aantal.resultaten").toInt()
    val formatter = TopResultFormatter()
    val embeddingService = OllamaEmbeddingService(loadEmbeddingSettings())

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        // Zelfde index als de vergelijking; vectoren worden hergebruikt als ze er al staan.
        PostgresSearchIndexer(database).build(
            SearchIndexSettings(schema = archive.schema, textSearchConfig = "dutch", normalizer = NoNormalization()),
            documents,
        )
        PostgresVectorIndexer(database, embeddingService).build(archive.schema, documents)

        val engines: List<SearchEngine> = listOf(
            KeywordSearchEngine(documents),
            PostgresSearchEngine(database, schema = archive.schema),
            VectorSearchEngine(database, embeddingService, schema = archive.schema, limit = resultCount),
        )

        println("${documents.size} records geladen, model ${embeddingService.model}. Typ een vraag (lege regel = stoppen).")
        while (true) {
            print("\nVraag> ")
            val line = readlnOrNull()?.trim().orEmpty()
            if (line.isEmpty() || line.equals("stop", ignoreCase = true)) break

            val vraag = line.substringBefore('|').trim()
            val terms = if ('|' in line) line.substringAfter('|').split(';').map { it.trim() }.filter { it.isNotEmpty() }
            else extractor.extract(vraag)
            println("Zoektermen voor trefwoorden en PostgreSQL: ${terms.joinToString(" ; ")}")

            engines.forEach { engine ->
                val start = System.nanoTime()
                val results = engine.search(SearchQuery(vraag, terms))
                val elapsed = (System.nanoTime() - start) / NANOS_PER_MS
                println("\n" + formatter.format(engine.name, results.take(resultCount), results.size, elapsed))
            }
        }
    }
}
