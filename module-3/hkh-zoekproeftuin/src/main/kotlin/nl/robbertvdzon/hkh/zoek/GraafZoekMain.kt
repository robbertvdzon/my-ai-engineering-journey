package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvReferenceQuestionLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion
import nl.robbertvdzon.hkh.zoek.benchmark.impl.BenchmarkService
import nl.robbertvdzon.hkh.zoek.benchmark.impl.CutoffComparisonPrinter
import nl.robbertvdzon.hkh.zoek.benchmark.impl.CutoffSummaryService
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.graph.impl.AliasExpandingSearchEngine
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphDocumentSearchEngine
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.HybridSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.createHybridSearch
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import nl.robbertvdzon.hkh.zoek.testdata.referenceQuestions
import nl.robbertvdzon.hkh.zoek.testset.impl.FileProefsetLoader

private val CUTOFFS = listOf(1, 3, 5, 10)

// R8p stap 5: vergelijkt de bestaande hybrid search (R5p) met hybrid search waaraan de graph is toegevoegd:
//  - "+ alias": extra zoekopdrachten met de andere namen van entiteiten uit de vraag;
//  - "+ graph": een lijst met de bronnen van de entiteiten uit de vraag (en hun directe buren), via RRF toegevoegd;
//  - beide samen.
// Op de graph-vragen (namen, naamvarianten, entiteiten in meerdere bronnen) en, als controle dat de graph niets verslechtert,
// op de vragen van R7p en de vijf fictieve vragen uit R1. De pool is de proefset van 104 artikelen.
fun main() {
    val settings = loadGraphSettings()
    val analysis = loadAnalysisSettings()
    val archive = loadArchiveSettings()
    val documents = FileProefsetLoader(archive, analysis).load().map { it.document }.associateBy { it.id }
    val load = { file: String -> TsvReferenceQuestionLoader(archive.copy(referenceQuestionsFile = file)).load() }
    val graphQuestions = load(settings.questionsFile)
    val controlQuestions = load(analysis.exactQuestionsFile) + referenceQuestions + load(analysis.broadQuestionsFile)
    (graphQuestions + controlQuestions).forEach { q -> check(q.requiredSourceIds.all { it in documents }) { "Vraag '${q.query.vraag}' verwijst naar een bron buiten de proefset" } }

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val graph = GraphComponents(settings, database)
        val embedding = createEmbeddingService(loadEmbeddingSettings())
        val hybridSettings = loadHybridSettings()
        val base = createHybridSearch(settings.hybridVariant, hybridSettings, database, embedding, analysis.schema)

        val graphEngine = GraphDocumentSearchEngine(graph.service, graph.linker, documents, name = "Alleen graph")
        val alias = AliasExpandingSearchEngine(base, graph.service, graph.linker, graph.normalizer, name = "Hybrid + alias")
        val withGraph = HybridSearchEngine(
            listOf(HybridComponent("hybrid", base, 1.0), HybridComponent("graph", graphEngine, settings.searchWeight)),
            hybridSettings.rrfK, hybridSettings.candidates, "Hybrid + graph",
        )
        val both = HybridSearchEngine(
            listOf(HybridComponent("hybrid+alias", alias, 1.0), HybridComponent("graph", graphEngine, settings.searchWeight)),
            hybridSettings.rrfK, hybridSettings.candidates, "Hybrid + alias + graph",
        )
        val baseline = HybridSearchEngine(listOf(HybridComponent("hybrid", base, 1.0)), hybridSettings.rrfK, hybridSettings.candidates, "Hybrid ${settings.hybridVariant} (R5p)")
        val engines = listOf<SearchEngine>(baseline, alias, withGraph, both, graphEngine)

        val benchmark = BenchmarkService()
        val summarizer = CutoffSummaryService()
        listOf("Graph-vragen" to graphQuestions, "Controlevragen (R7p exact, R1 fictief, R7p breed)" to controlQuestions).forEach { (title, questions) ->
            println("=== $title: ${questions.size} vragen, pool ${documents.size} artikelen ===\n")
            val reports = engines.associate { it.name to benchmark.run(it, questions) }
            println(CutoffComparisonPrinter(CUTOFFS).format(reports.map { (name, r) -> summarizer.summarize(name, r, CUTOFFS) }))
            if (questions === graphQuestions || System.getenv("ZOEK_GRAAF_DEBUG") == "ja") printPerQuestion(reports, questions, graph, questions !== graphQuestions)
        }
    }
}

// Per vraag de positie van elke vereiste bron: zo zie je waar de graph helpt of schaadt.
private fun printPerQuestion(reports: Map<String, List<QuestionReport>>, questions: List<ReferenceQuestion>, graph: GraphComponents, onlyDifferences: Boolean) {
    println("\nPositie van de vereiste bronnen per vraag (– = niet in de top 50):")
    questions.forEachIndexed { index, question ->
        val signature = reports.values.map { all -> question.requiredSourceIds.map { id -> all[index].results.indexOfFirst { it.document.id == id } } }
        if (onlyDifferences && signature.take(4).distinct().size == 1) return@forEachIndexed
        println("\n${question.query.vraag}  [${question.requiredSourceIds.size} bronnen]")
        println("  gekoppeld: " + graph.linker.link(question.query).joinToString { "${it.phrase}→${it.match.entity.typeId}:${it.match.entity.name.take(24)}(${"%.2f".format(java.util.Locale.US, it.match.score)})" }.ifEmpty { "–" })
        reports.forEach { (name, all) ->
            val results = all[index].results
            val ranks = question.requiredSourceIds.map { id -> results.indexOfFirst { it.document.id == id }.let { if (it < 0) "–" else "${it + 1}" } }
            println("  ${name.take(26).padEnd(26)} ${ranks.joinToString(" ")}")
        }
    }
}
