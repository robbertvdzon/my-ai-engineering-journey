package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.impl.PostgresAnalysisStore
import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvReferenceQuestionLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion
import nl.robbertvdzon.hkh.zoek.benchmark.impl.BenchmarkService
import nl.robbertvdzon.hkh.zoek.benchmark.impl.CutoffComparisonPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.CutoffSummaryService
import nl.robbertvdzon.hkh.zoek.chunk.DocumentChunk
import nl.robbertvdzon.hkh.zoek.chunk.impl.PostgresChunkVectorIndexer
import nl.robbertvdzon.hkh.zoek.chunk.impl.WordChunkingService
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.impl.ChunkVectorSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.HybridSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.representation.Representation
import nl.robbertvdzon.hkh.zoek.representation.impl.AnalysisRepresentationBuilder
import nl.robbertvdzon.hkh.zoek.testdata.referenceQuestions
import nl.robbertvdzon.hkh.zoek.testset.impl.FileProefsetLoader
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexer
import java.util.Locale

private val CUTOFFS = listOf(1, 3, 5, 10)
private val DUTCH = Locale.forLanguageTag("nl-NL")

// R7p stap 5 en 6: maakt embeddings van de originele tekst, de samenvatting, de onderwerpen en de feiten (bewaard in
// de analyses van AnalyseBenchmarkMain) en vergelijkt de zoekkwaliteit. Zelfde embeddingmodel, exact zoeken.
// ZOEK_REPRESENTATIE_MODELLEN: de modelvarianten (A–D) waarvan de analyses worden gebruikt, standaard "C,D".
// Alleen modellen met een analyse voor (bijna) alle artikelen zijn eerlijk te vergelijken; de dekking staat in het rapport.
fun main() {
    val analysis = loadAnalysisSettings()
    val archive = loadArchiveSettings()
    val entries = FileProefsetLoader(archive, analysis).load()
    val documents = entries.map { it.document }
    val ids = documents.map { it.id }.toSet()
    val loader = { file: String -> TsvReferenceQuestionLoader(archive.copy(referenceQuestionsFile = file)).load() }
    val exact = loader(analysis.exactQuestionsFile) + referenceQuestions
    val broad = loader(analysis.broadQuestionsFile)
    (exact + broad).forEach { q -> check(q.requiredSourceIds.all { it in ids }) { "Vraag '${q.query.vraag}' verwijst naar een bron buiten de proefset" } }
    println("Proefset ${documents.size} artikelen; ${exact.size} exacte en ${broad.size} brede vragen.\n")

    val embeddingService = createEmbeddingService(loadEmbeddingSettings())
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val schema = analysis.schema
        PostgresSearchIndexer(database).build(SearchIndexSettings(schema, "dutch", NoNormalization()), documents)
        val original = PostgresVectorIndexer(database, embeddingService).build(schema, documents)
        println("A originele tekst: ${original.embedded} vectoren berekend, ${original.reused} hergebruikt (model ${embeddingService.model}).")

        val store = PostgresAnalysisStore(database, schema)
        val indexer = PostgresChunkVectorIndexer(database, embeddingService, WordChunkingService())
        val builder = AnalysisRepresentationBuilder()
        val engines = mutableListOf<SearchEngine>()
        engines += PostgresSearchEngine(database, schema = schema, name = "FTS op originele tekst")
        val original10 = VectorSearchEngine(database, embeddingService, schema = schema, limit = 50, name = "A originele tekst")
        engines += original10

        val generators = (System.getenv("ZOEK_REPRESENTATIE_MODELLEN") ?: "C,D").split(',').map { analysis.variant(it.trim()) }
        val facts = mutableMapOf<String, SearchEngine>()
        generators.forEach { generator ->
            val outcomes = store.loadAll(generator.provider, generator.model, analysis.promptVersion, AnalysisMode.COMBINED).filterValues { it.usable && it.documentId in ids }
            println("\nAnalyses van ${generator.id} ${generator.model}: ${outcomes.size}/${documents.size} artikelen.")
            listOf(Representation.SUMMARY, Representation.TOPICS, Representation.FACTS, Representation.FACTS_WITH_EVIDENCE).forEach { representation ->
                val chunks = outcomes.values.flatMap { outcome ->
                    builder.build(representation, outcome.analysis!!).mapIndexed { index, text -> DocumentChunk(outcome.documentId, index, text) }
                }
                val variant = "rep-${representation.letter}-${generator.id}"
                val report = indexer.buildFromChunks(schema, variant, outcomes.size, chunks)
                val covered = chunks.map { it.documentId }.toSet().size
                println(
                    "  ${representation.letter} ${representation.description}: ${report.chunks} vectoren voor $covered artikelen (${report.embedded} berekend in " +
                        "${String.format(DUTCH, "%.1f", report.embedSeconds)} s, ${report.storageBytes / 1024} KB)",
                )
                val engine = ChunkVectorSearchEngine(database, embeddingService, variant, "${representation.letter} ${representation.description} (${generator.id} ${generator.model.substringAfterLast('/')})", schema, 50)
                engines += engine
                if (representation == Representation.FACTS) facts[generator.id] = engine
            }
        }
        // Eén vergelijking tussen de originele tekst en de feiten: werken ze samen beter dan apart?
        facts.forEach { (generatorId, factEngine) ->
            engines += HybridSearchEngine(
                listOf(HybridComponent("A", original10, 1.0), HybridComponent("D", factEngine, 1.0)),
                60, 50, "RRF A + D ($generatorId)",
            )
        }

        val benchmark = BenchmarkService()
        val summarizer = CutoffSummaryService()
        val reportsPerSet = mutableMapOf<String, Map<String, List<QuestionReport>>>()
        listOf("Exacte vragen (gebeurtenis, datum, naam)" to exact, "Brede vragen (onderwerp)" to broad).forEach { (title, questions) ->
            println("\n=== $title: ${questions.size} vragen ===\n")
            val reports = engines.associate { it.name to benchmark.run(it, questions) }
            reportsPerSet[title] = reports
            println(CutoffComparisonPrinter(CUTOFFS).format(reports.map { (name, r) -> summarizer.summarize(name, r, CUTOFFS) }))
        }
        printPassages(reportsPerSet.getValue("Exacte vragen (gebeurtenis, datum, naam)"), exact, "exact")
        printPassages(reportsPerSet.getValue("Brede vragen (onderwerp)"), broad, "breed")
    }
}

// Voor de handmatige beoordeling: per vraag de beste passage van elke vectorvariant, en op welke plaats de vereiste bron staat.
private fun printPassages(reports: Map<String, List<QuestionReport>>, questions: List<ReferenceQuestion>, label: String) {
    println("\n=== Gevonden passages ($label), voor handmatige beoordeling ===")
    questions.forEachIndexed { index, question ->
        println("\nVraag: ${question.query.vraag}   [vereist: ${question.requiredSourceIds.joinToString()}]")
        reports.filterKeys { it.startsWith("A ") || it.startsWith("B ") || it.startsWith("C ") || it.startsWith("D ") || it.startsWith("E ") }.forEach { (name, all) ->
            val results = all[index].results
            val best = results.firstOrNull()
            val rank = question.requiredSourceIds.map { id -> results.indexOfFirst { it.document.id == id }.let { if (it < 0) "–" else "#${it + 1}" } }
            val passage = (best?.fragment ?: best?.document?.tekst.orEmpty()).replace(Regex("\\s+"), " ").take(110)
            println("  ${name.take(34).padEnd(34)} bron ${rank.joinToString("/")}  eerste: ${best?.document?.id ?: "-"} \"$passage\"")
        }
    }
}
