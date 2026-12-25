package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.cli.impl.StopwordTermExtractor
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.eindtest.EindtestQuestion
import nl.robbertvdzon.hkh.zoek.eindtest.JudgeVerdict
import nl.robbertvdzon.hkh.zoek.eindtest.QuestionType
import nl.robbertvdzon.hkh.zoek.eindtest.impl.LlmAnswerJudge
import nl.robbertvdzon.hkh.zoek.eindtest.impl.TsvEindtestLoader
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphDocumentSearchEngine
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.HybridSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.createOptimizedHybridSearch
import nl.robbertvdzon.hkh.zoek.llm.BudgetExceededException
import nl.robbertvdzon.hkh.zoek.llm.apiKeyAvailable
import nl.robbertvdzon.hkh.zoek.llm.impl.FileLlmLedger
import nl.robbertvdzon.hkh.zoek.llm.impl.LedgerLlmClient
import nl.robbertvdzon.hkh.zoek.llm.impl.createLlmClient
import nl.robbertvdzon.hkh.zoek.llm.loadLlmSettings
import nl.robbertvdzon.hkh.zoek.rag.AnswerStatus
import nl.robbertvdzon.hkh.zoek.rag.RagResult
import nl.robbertvdzon.hkh.zoek.rag.RagSettings
import nl.robbertvdzon.hkh.zoek.rag.impl.DefaultRagService
import nl.robbertvdzon.hkh.zoek.rag.impl.JsonAnswerValidator
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.testset.impl.FileProefsetLoader
import nl.robbertvdzon.hkh.zoek.vector.loadHnswSettings
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.Executors

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 2) = String.format(NL, "%.${d}f", v)
private class AnswerOutcome(val question: EindtestQuestion, val rag: RagResult?, val error: String?, val verdict: JudgeVerdict?, val goldOffered: Boolean)

// R10p stap 3: drie antwoordmodellen met dezelfde vragen, bronnen en instructies. De bronnen komen van één zoekstrategie (de selectieve hybrid
// met graph) en worden eenmalig opgehaald. Beoordeling door een ander model dan de antwoorders. ALLE betaalde aanroepen gaan door het kasboek met
// maximumbudget (eindtest.budget.usd); een herhaalde run haalt antwoorden uit het kasboek.
// De brontekst van de bij de testvragen gevonden artikelen gaat naar OpenRouter (toestemming van Robbert voor deze eindbenchmark).
fun main() {
    check(apiKeyAvailable()) { "Zet OPENROUTER_TOKEN (of OPENROUTER_API_KEY) in de omgeving." }
    val props = loadProperties("/zoekproeftuin.properties")
    val schema = props.setting("speed.schema")
    val graphSettings = loadGraphSettings()
    val hybridSettings = loadHybridSettings()
    val archive = loadArchiveSettings()
    val ledger = FileLlmLedger(Path.of("module-3", "hkh-zoekproeftuin", archive.directory, props.setting("eindtest.kasboek")), props.setting("eindtest.budget.usd").toDouble())
    val questions = TsvEindtestLoader(archive, StopwordTermExtractor(graphSettings.stopwords)).load()
    println("${questions.size} vragen; kasboek: $${f(ledger.spentUsd, 3)} besteed van $${f(ledger.maxUsd)}.")

    val ragSettings = RagSettings(graphSettings.hybridVariant, props.setting("eindtest.aantal.bronnen").toInt(), props.setting("eindtest.max.tekens.per.bron").toInt())
    val llmBase = loadLlmSettings().copy(maxTokens = props.setting("eindtest.max.tokens").toInt())
    fun client(model: String) = LedgerLlmClient(createLlmClient("openrouter", model, llmBase), model, ledger)
    val models = listOf("laag", "midden", "hoog").associateWith { props.setting("eindtest.model.$it") }
    val judge = LlmAnswerJudge(client(props.setting("eindtest.model.beoordelaar")))

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val embedding = createEmbeddingService(loadEmbeddingSettings())
        val graph = GraphComponents(graphSettings, database)
        val proef = FileProefsetLoader(archive, loadAnalysisSettings()).load().map { it.document }.associateBy { it.id }
        val selective = createOptimizedHybridSearch(graphSettings.hybridVariant, hybridSettings, database, embedding, schema, loadHnswSettings(), 0)
        val engine = HybridSearchEngine(
            listOf(HybridComponent("hybrid", selective, 1.0), HybridComponent("graph", GraphDocumentSearchEngine(graph.service, graph.linker, proef, name = "Graph"), graphSettings.searchWeight)),
            hybridSettings.rrfK, hybridSettings.candidates, "Hybrid met selectieve fuzzy + graph",
        )
        // Eenmalig ophalen: alle modellen krijgen exact dezelfde bronnen.
        val fixed = questions.associate { it.query.vraag to engine.search(it.query).take(ragSettings.sourceCount) }
        val fixedEngine = object : SearchEngine {
            override val name = "vaste bronnen"
            override fun search(query: SearchQuery) = fixed.getValue(query.vraag)
        }

        val pool = Executors.newFixedThreadPool(6)
        val results = models.mapValues { (tier, model) ->
            val rag = DefaultRagService(fixedEngine, client(model), JsonAnswerValidator(), ragSettings)
            println("Model $tier: $model …")
            questions.map { q ->
                pool.submit<AnswerOutcome> {
                    val gold = q.requiredSourceIds.isEmpty() || q.requiredSourceIds.any { id -> fixed.getValue(q.query.vraag).any { it.document.id == id } }
                    try {
                        val result = rag.answer(q.query)
                        val text = result.validation.answer?.answer
                        val verdict = if (q.type == QuestionType.ONBEANTWOORDBAAR) null
                        else if (text == null) JudgeVerdict(0, 0, "Geen leesbaar antwoord", null) else judge.judge(q.query.vraag, q.referenceAnswer, text)
                        AnswerOutcome(q, result, null, verdict, gold)
                    } catch (e: BudgetExceededException) { AnswerOutcome(q, null, "budget", null, gold) } catch (e: Exception) { AnswerOutcome(q, null, e.message?.take(120), null, gold) }
                }
            }.map { it.get() }
        }
        pool.shutdown()

        println("\nBesteed: $${f(ledger.spentUsd, 3)} van $${f(ledger.maxUsd)} (aanroepen zonder gemelde kosten: ${ledger.unpriced}).\n")
        println("| Model | Antwoord geldig | Bronnen geldig (alle claims) | Gem. juistheid (0-2) | Gem. volledigheid (0-2) | Gem. tijd | p95 | Kosten per vraag | Mislukt |")
        println("|---|---:|---:|---:|---:|---:|---:|---:|---:|")
        results.forEach { (tier, outcomes) ->
            val done = outcomes.filter { it.rag != null }
            val judged = done.mapNotNull { it.verdict }
            val times = done.map { it.rag!!.llm.durationMs }.sorted()
            val answered = done.filter { it.question.type != QuestionType.ONBEANTWOORDBAAR }
            println(
                "| $tier: ${models.getValue(tier).substringAfter('/')} | ${f(done.count { it.rag!!.accepted } * 100.0 / done.size, 0)}% | " +
                    "${f(done.count { it.rag!!.validation.answer != null && it.rag.validation.errors.isEmpty() } * 100.0 / done.size, 0)}% | " +
                    "${f(judged.map { it.correctness }.average())} | ${f(judged.map { it.completeness }.average())} | ${f(times.average() / 1000, 1)} s | ${f(times[(times.size * 0.95).toInt().coerceAtMost(times.size - 1)] / 1000, 1)} s | " +
                    "$${f(done.mapNotNull { it.rag!!.llm.costUsd }.average(), 4)} | ${outcomes.size - done.size} |",
            )
            if (answered.isEmpty()) return@forEach
        }

        println("\nPer vraagtype: juistheid (0-2) / aandeel waarbij de gezochte bronnen bij de aangeboden bronnen zaten")
        println("| Type | Vragen | Bron aangeboden | " + models.keys.joinToString(" | ") + " |")
        println("|---|---:|---:|" + models.keys.joinToString("") { "---:|" })
        QuestionType.entries.forEach { type ->
            val qs = questions.filter { it.type == type }
            if (qs.isEmpty()) return@forEach
            val offered = results.values.first().filter { it.question.type == type }.count { it.goldOffered } * 100.0 / qs.size
            val cells = results.map { (_, outcomes) ->
                val of = outcomes.filter { it.question.type == type && it.rag != null }
                when (type) {
                    QuestionType.ONBEANTWOORDBAAR -> "${f(of.count { it.rag!!.validation.answer?.status == AnswerStatus.INSUFFICIENT_EVIDENCE } * 100.0 / of.size, 0)}% weigert"
                    QuestionType.TEGENSTRIJDIG -> "${f(of.mapNotNull { it.verdict }.map { it.correctness }.average())} (${of.count { it.rag!!.validation.answer?.status == AnswerStatus.CONFLICTING }}/${of.size} meldt tegenspraak)"
                    else -> f(of.mapNotNull { it.verdict }.map { it.correctness }.average())
                }
            }
            println("| $type | ${qs.size} | ${f(offered, 0)}% | ${cells.joinToString(" | ")} |")
        }
        println("\nJuistheid alleen bij vragen waar een gezochte bron is aangeboden:")
        results.forEach { (tier, outcomes) ->
            val v = outcomes.filter { it.goldOffered && it.verdict != null && it.question.type != QuestionType.ONBEANTWOORDBAAR }.mapNotNull { it.verdict }
            println("  $tier: juistheid ${f(v.map { it.correctness }.average())}, volledigheid ${f(v.map { it.completeness }.average())} (${v.size} vragen)")
        }
        results.forEach { (tier, outcomes) -> outcomes.filter { it.error != null }.forEach { println("  FOUT $tier: ${it.question.query.vraag.take(60)}: ${it.error}") } }
    }
}
