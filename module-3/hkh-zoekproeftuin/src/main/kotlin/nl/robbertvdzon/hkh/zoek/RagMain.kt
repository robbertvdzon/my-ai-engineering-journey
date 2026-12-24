package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvReferenceQuestionLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion
import nl.robbertvdzon.hkh.zoek.cli.impl.TextRagResultFormatter
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.createHybridSearch
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.llm.API_KEY_VARIABLE
import nl.robbertvdzon.hkh.zoek.llm.apiKeyAvailable
import nl.robbertvdzon.hkh.zoek.llm.impl.OpenRouterLlmClient
import nl.robbertvdzon.hkh.zoek.llm.loadLlmSettings
import nl.robbertvdzon.hkh.zoek.rag.AnswerStatus
import nl.robbertvdzon.hkh.zoek.rag.RagResult
import nl.robbertvdzon.hkh.zoek.rag.impl.DefaultRagService
import nl.robbertvdzon.hkh.zoek.rag.impl.JsonAnswerValidator
import nl.robbertvdzon.hkh.zoek.rag.loadRagSettings
import nl.robbertvdzon.hkh.zoek.testdata.fictionalDocuments
import nl.robbertvdzon.hkh.zoek.testdata.referenceQuestions
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexer
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// Vragen waarbij we een bepaalde status verwachten. Vragen zonder vereiste bron horen INSUFFICIENT_EVIDENCE te geven.
// De fictieve vraag over de vestiging is bewust tegenstrijdig (F1/F2 tegenover F4).
private const val CONFLICT_QUESTION = "Welke bronnen spreken elkaar tegen over de vestiging?"

// R6p: beantwoordt de vijf fictieve vragen (F1–F4) en de tien HKH-referentievragen met RAG en toont per vraag het
// antwoord, de controle, de snelheid en de kosten. Het taalmodel staat in zoekproeftuin.properties (ZOEK_LLM_MODEL).
// Vereist: OPENROUTER_TOKEN of OPENROUTER_API_KEY (door jou gezet), start-database.sh en Ollama met bge-m3.
// LET OP: de brontekst gaat naar OpenRouter. De fictieve vragen bevatten geen echte gegevens; voor de echte HKH-vragen
// vraagt dit programma eerst om bevestiging (of zet ZOEK_RAG_ECHTE_DATA=ja om die vraag over te slaan).
fun main() {
    if (!apiKeyAvailable()) {
        println("Zet eerst zelf je OpenRouter-sleutel in de omgevingsvariabele $API_KEY_VARIABLE en start opnieuw.")
        return
    }
    val ragSettings = loadRagSettings()
    val llm = OpenRouterLlmClient(loadLlmSettings())
    val hybrid = loadHybridSettings()
    val embeddingService = createEmbeddingService(loadEmbeddingSettings())
    val formatter = TextRagResultFormatter()
    val outcomes = mutableListOf<Pair<String, Outcome>>()

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        fun runSet(title: String, schema: String, questions: List<ReferenceQuestion>) {
            println("\n################ $title ################\n")
            val service = DefaultRagService(createHybridSearch(ragSettings.variantId, hybrid, database, embeddingService, schema), llm, JsonAnswerValidator(), ragSettings)
            questions.forEach { question ->
                val result = try {
                    service.answer(question.query)
                } catch (e: Exception) {
                    println("Vraag '${question.query.vraag}' mislukt: ${e.message}\n")
                    return@forEach
                }
                println(formatter.format(result))
                val outcome = judge(question, result)
                println("Controle: ${outcome.remark}\n")
                outcomes += title to outcome
            }
        }

        // 1. Fictief: F1–F4 in schema public.
        PostgresSearchIndexer(database).build(
            SearchIndexSettings(schema = "public", textSearchConfig = "dutch", normalizer = NoNormalization()),
            fictionalDocuments,
        )
        PostgresVectorIndexer(database, embeddingService).build("public", fictionalDocuments)
        runSet("Fictieve vragen (R1)", "public", referenceQuestions)

        // 2. Echt archief, alleen na bevestiging.
        if (confirmRealData(ragSettings.sourceCount)) runRealQuestions(database, embeddingService) { schema, questions -> runSet("HKH-referentievragen", schema, questions) }
    }
    printSummary(outcomes)
}

private fun runRealQuestions(database: Database, embeddingService: nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService, run: (String, List<ReferenceQuestion>) -> Unit) {
    val archive = loadArchiveSettings()
    val documents = TsvArchiveLoader(archive).load()
    PostgresSearchIndexer(database).build(
        SearchIndexSettings(schema = archive.schema, textSearchConfig = "dutch", normalizer = NoNormalization()),
        documents,
    )
    PostgresVectorIndexer(database, embeddingService).build(archive.schema, documents)
    run(archive.schema, TsvReferenceQuestionLoader(archive).load())
}

private fun confirmRealData(sourceCount: Int): Boolean {
    if (System.getenv("ZOEK_RAG_ECHTE_DATA") == "ja") return true
    println(
        "\nDe tien HKH-vragen sturen per vraag de tekst van maximaal $sourceCount echte archiefrecords naar OpenRouter " +
            "en het gekozen model. Dat verlaat je computer. Doorgaan? (ja/nee)",
    )
    return readlnOrNull()?.trim().equals("ja", ignoreCase = true)
}

private data class Outcome(
    val question: String,
    val status: AnswerStatus?,
    val accepted: Boolean,
    val claims: Int,
    val requiredOffered: String,
    val requiredCited: String,
    val searchMs: Double,
    val llmMs: Double,
    val tokens: Int,
    val costUsd: Double?,
    val remark: String,
)

// Wat automatisch te controleren is: de status, en of de vereiste bronnen aangeboden en aangehaald zijn.
// Historische juistheid en volledigheid beoordeelt een mens aan de hand van het antwoord en het bewijs.
private fun judge(question: ReferenceQuestion, result: RagResult): Outcome {
    val required = question.requiredSourceIds
    val offered = result.sources.map { it.document.id }
    val cited = result.validation.answer?.claims?.map { it.sourceId }.orEmpty().toSet()
    val status = result.validation.answer?.status
    val expected = when {
        question.query.vraag == CONFLICT_QUESTION -> AnswerStatus.CONFLICTING
        required.isEmpty() -> AnswerStatus.INSUFFICIENT_EVIDENCE
        else -> null
    }
    val remarks = buildList {
        if (!result.accepted) add("antwoord afgekeurd")
        if (expected != null) add(if (status == expected) "status zoals verwacht ($expected)" else "status $status, verwacht $expected")
        if (required.isNotEmpty()) add("vereiste bronnen aangeboden ${required.count { it in offered }}/${required.size}, aangehaald ${required.count { it in cited }}/${required.size}")
        val wrong = cited.filter { it !in required }
        if (required.isNotEmpty() && wrong.isNotEmpty()) add("ook aangehaald: ${wrong.joinToString()}")
    }
    return Outcome(
        question = question.query.vraag,
        status = status,
        accepted = result.accepted,
        claims = result.validation.answer?.claims?.size ?: 0,
        requiredOffered = if (required.isEmpty()) "–" else "${required.count { it in offered }}/${required.size}",
        requiredCited = if (required.isEmpty()) "–" else "${required.count { it in cited }}/${required.size}",
        searchMs = result.searchMs,
        llmMs = result.llm.durationMs,
        tokens = result.llm.inputTokens + result.llm.outputTokens,
        costUsd = result.llm.costUsd,
        remark = remarks.joinToString("; ").ifEmpty { "geen automatische bevindingen" },
    )
}

private fun printSummary(outcomes: List<Pair<String, Outcome>>) {
    if (outcomes.isEmpty()) return
    println("\n=== Samenvatting ===\n")
    println("| Set | Vraag | Status | Goedgekeurd | Claims | Vereist aangeboden | Vereist aangehaald | Zoeken | LLM | Tokens | Kosten |")
    println("|---|---|---|---|---:|---:|---:|---:|---:|---:|---:|")
    outcomes.forEach { (set, o) ->
        println(
            "| $set | ${o.question} | ${o.status ?: "–"} | ${if (o.accepted) "ja" else "NEE"} | ${o.claims} | ${o.requiredOffered} | ${o.requiredCited} | " +
                "${String.format(DUTCH, "%,.0f", o.searchMs)} ms | ${String.format(DUTCH, "%,.0f", o.llmMs)} ms | ${o.tokens} | ${o.costUsd?.let { "$" + String.format(Locale.US, "%.4f", it) } ?: "?"} |",
        )
    }
    val total = outcomes.mapNotNull { it.second.costUsd }.sum()
    println("\nTotale kosten: $${String.format(Locale.US, "%.4f", total)} voor ${outcomes.size} vragen; afgekeurd: ${outcomes.count { !it.second.accepted }}.")
}
