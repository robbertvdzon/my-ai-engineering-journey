package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.cli.impl.StopwordTermExtractor
import nl.robbertvdzon.hkh.zoek.cli.impl.TextRagResultFormatter
import nl.robbertvdzon.hkh.zoek.cli.impl.TopHybridFormatter
import nl.robbertvdzon.hkh.zoek.cli.impl.TopResultFormatter
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.HybridSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.createHybridSearch
import nl.robbertvdzon.hkh.zoek.llm.apiKeyAvailable
import nl.robbertvdzon.hkh.zoek.llm.impl.OpenRouterLlmClient
import nl.robbertvdzon.hkh.zoek.llm.loadLlmSettings
import nl.robbertvdzon.hkh.zoek.rag.impl.DefaultRagService
import nl.robbertvdzon.hkh.zoek.rag.impl.JsonAnswerValidator
import nl.robbertvdzon.hkh.zoek.rag.loadRagSettings
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresTrigramSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.rerank.impl.LlamaServerReranker
import nl.robbertvdzon.hkh.zoek.rerank.loadRerankSettings
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexer

private const val NANOS_PER_MS = 1_000_000.0

// Interactief zoeken in de echte records (standaard 700; het hele archief via ZOEK_SELECTIE_PER_COLLECTIE=alle en
// ZOEK_BRON_SCHEMA=volledig) met alle zoekmachines, de hybride combinatie (RRF) en reranking.
// Een vraag intypen is genoeg. Eigen zoektermen voor trefwoorden, PostgreSQL en fuzzy: "vraag | term een; term twee".
// "#3" toont de volledige brontekst van resultaat 3 uit de laatste lijst. Stoppen: lege regel of "stop".
// "/rag vraag" laat een taalmodel (OpenRouter) de vraag beantwoorden op de beste bronnen, met controle van het antwoord.
// Daarvoor moet je zelf OPENROUTER_TOKEN of OPENROUTER_API_KEY zetten. LET OP: de brontekst van die bronnen gaat dan naar OpenRouter.
// De reranker wordt overgeslagen als hij niet draait (start-reranker.sh).
fun main() {
    val archive = loadArchiveSettings()
    val documents = TsvArchiveLoader(archive).load()
    val config = loadProperties("/zoekproeftuin.properties")
    val extractor = StopwordTermExtractor(config.setting("cli.stopwoorden").split(",").map { it.trim() }.toSet())
    val resultCount = config.setting("cli.aantal.resultaten").toInt()
    val formatter = TopResultFormatter()
    val embeddingService = createEmbeddingService(loadEmbeddingSettings())

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        // Zelfde index als de vergelijking; vectoren worden hergebruikt als ze er al staan.
        PostgresSearchIndexer(database).build(
            SearchIndexSettings(schema = archive.schema, textSearchConfig = "dutch", normalizer = NoNormalization()),
            documents,
        )
        PostgresVectorIndexer(database, embeddingService).build(archive.schema, documents)

        val hybridSettings = loadHybridSettings(config)
        val fts = PostgresSearchEngine(database, schema = archive.schema)
        val fuzzy = PostgresTrigramSearchEngine(database, schema = archive.schema)
        val engines: List<SearchEngine> = listOf(
            KeywordSearchEngine(documents),
            fts,
            fuzzy,
            VectorSearchEngine(database, embeddingService, schema = archive.schema, limit = resultCount),
        )
        val variant = hybridSettings.variant(hybridSettings.defaultVariantId)
        val candidateVector = VectorSearchEngine(database, embeddingService, schema = archive.schema, limit = hybridSettings.candidates)
        val labeled = mapOf("fts" to fts, "fuzzy" to fuzzy, "vector" to candidateVector)
        val hybrid = HybridSearchEngine(
            variant.weights.map { (label, weight) -> HybridComponent(label, labeled.getValue(label), weight) },
            hybridSettings.rrfK,
            hybridSettings.candidates,
        )
        val hybridTitle = "Hybrid ${variant.id} — ${variant.description} (RRF k=${hybridSettings.rrfK})"
        val reranker = LlamaServerReranker(loadRerankSettings())
        var rerankerAvailable = true
        val hybridFormatter = TopHybridFormatter()
        var lastShown: List<SearchResult> = emptyList()
        val ragSettings = loadRagSettings()
        val ragService = DefaultRagService(
            createHybridSearch(ragSettings.variantId, hybridSettings, database, embeddingService, archive.schema),
            OpenRouterLlmClient(loadLlmSettings()),
            JsonAnswerValidator(),
            ragSettings,
        )
        val ragFormatter = TextRagResultFormatter()

        println("${documents.size} records geladen, model ${embeddingService.model}. Typ een vraag (lege regel = stoppen).")
        while (true) {
            print("\nVraag> ")
            val line = readlnOrNull()?.trim().orEmpty()
            if (line.isEmpty() || line.equals("stop", ignoreCase = true)) break
            if (line.startsWith("#")) {
                val number = line.removePrefix("#").trim().toIntOrNull()
                if (number == null || number !in 1..lastShown.size) println("Typ #<nummer> met een nummer uit de laatste lijst (1-${lastShown.size}).")
                else println(hybridFormatter.formatSource(number, lastShown[number - 1]))
                continue
            }

            if (line.startsWith("/rag ")) {
                val ragQuestion = line.removePrefix("/rag ").substringBefore('|').trim()
                val ragTerms = if ('|' in line) line.substringAfter('|').split(';').map { it.trim() }.filter { it.isNotEmpty() }
                else extractor.extract(ragQuestion)
                if (!apiKeyAvailable()) {
                    println("Zet eerst zelf je OpenRouter-sleutel in de omgevingsvariabele OPENROUTER_TOKEN of OPENROUTER_API_KEY en start de CLI opnieuw.")
                } else {
                    val result = try {
                        ragService.answer(SearchQuery(ragQuestion, ragTerms))
                    } catch (e: Exception) {
                        println("RAG mislukt: ${e.message}")
                        null
                    }
                    if (result != null) {
                        println("\n" + ragFormatter.format(result))
                        lastShown = result.sources
                    }
                }
                continue
            }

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

            val query = SearchQuery(vraag, terms)
            val start = System.nanoTime()
            val outcome = hybrid.searchDetailed(query)
            val hybridMs = (System.nanoTime() - start) / NANOS_PER_MS
            println("\n" + hybridFormatter.formatHybrid(hybridTitle, outcome.hits, resultCount, hybridMs))
            val candidates = outcome.hits.map { it.result }
            lastShown = candidates

            if (rerankerAvailable && candidates.isNotEmpty()) {
                try {
                    val rerankStart = System.nanoTime()
                    val reranked = reranker.rerank(vraag, candidates.take(hybridSettings.candidates))
                    val rerankMs = (System.nanoTime() - rerankStart) / NANOS_PER_MS
                    println("\n" + hybridFormatter.formatReranked("Na reranking met ${reranker.name}", candidates, reranked, resultCount, rerankMs))
                    lastShown = reranked
                } catch (e: java.io.IOException) {
                    rerankerAvailable = false
                    println("\nReranker niet bereikbaar (start start-reranker.sh), reranking overgeslagen: ${e.message}")
                }
            }
            println("\n#<nummer> toont de brontekst van dat resultaat in de laatste lijst.")
        }
    }
}
