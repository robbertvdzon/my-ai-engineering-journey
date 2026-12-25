package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.cli.impl.StopwordTermExtractor
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.eindtest.ClaimVerdict
import nl.robbertvdzon.hkh.zoek.eindtest.QuestionType
import nl.robbertvdzon.hkh.zoek.eindtest.TestClaim
import nl.robbertvdzon.hkh.zoek.eindtest.impl.ClaimMutator
import nl.robbertvdzon.hkh.zoek.eindtest.impl.LlmClaimChecker
import nl.robbertvdzon.hkh.zoek.eindtest.impl.TsvEindtestLoader
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import nl.robbertvdzon.hkh.zoek.llm.BudgetExceededException
import nl.robbertvdzon.hkh.zoek.llm.apiKeyAvailable
import nl.robbertvdzon.hkh.zoek.llm.impl.FileLlmLedger
import nl.robbertvdzon.hkh.zoek.llm.impl.LedgerLlmClient
import nl.robbertvdzon.hkh.zoek.llm.impl.createLlmClient
import nl.robbertvdzon.hkh.zoek.llm.loadLlmSettings
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.Executors

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 1) = String.format(NL, "%.${d}f", v)
private fun pct(part: Int, total: Int) = if (total == 0) "–" else "${f(part * 100.0 / total, 0)}% ($part/$total)"

// R10p stap 4: test van de broncontrole met juiste en bewust foute beweringen.
// Juiste beweringen: zinnen met een jaartal uit de referentieantwoorden (bij hun gouden bronnen). Foute beweringen: dezelfde zinnen met een
// vervangen jaartal of eigennaam (deterministisch, zie ClaimMutator). De controleur krijgt alleen de bewering en de gouden bronnen.
// Metingen: ontdekte fouten, onterecht afgekeurde juiste beweringen, en nieuwe fouten die in een correctie komen.
fun main() {
    check(apiKeyAvailable()) { "Zet OPENROUTER_TOKEN (of OPENROUTER_API_KEY) in de omgeving." }
    val props = loadProperties("/zoekproeftuin.properties")
    val archive = loadArchiveSettings()
    val graphSettings = loadGraphSettings()
    val ledger = FileLlmLedger(Path.of("module-3", "hkh-zoekproeftuin", archive.directory, props.setting("eindtest.kasboek")), props.setting("eindtest.budget.usd").toDouble())
    val llmBase = loadLlmSettings().copy(maxTokens = props.setting("eindtest.max.tokens").toInt())
    fun client(model: String) = LedgerLlmClient(createLlmClient("openrouter", model, llmBase), model, ledger)
    val checkers = listOf("laag", "hoog").associateWith { props.setting("eindtest.model.$it") }

    val questions = TsvEindtestLoader(archive, StopwordTermExtractor(graphSettings.stopwords)).load().filter { it.type != QuestionType.ONBEANTWOORDBAAR }
    val mutator = ClaimMutator(setOf("heemskerk", "castricum", "beverwijk", "haarlem", "nederland"))
    val pool = questions.flatMap { q -> Regex("\\p{Lu}[\\p{L}'-]{3,}").findAll(q.referenceAnswer).map { it.value }.toList() }.distinct().sorted()
    val claims = mutableListOf<TestClaim>()
    questions.forEachIndexed { index, q ->
        val sentence = mutator.sentences(q.referenceAnswer).firstOrNull() ?: return@forEachIndexed
        val sources = q.requiredSourceIds.take(4)
        claims += mutator.correct(sentence, index, sources)
        val mutation = if (index % 2 == 0) mutator.mutateYear(sentence, index) ?: mutator.mutateName(sentence, pool, index) else mutator.mutateName(sentence, pool, index) ?: mutator.mutateYear(sentence, index)
        mutation?.let { (text, label) -> claims += TestClaim(text, index, sources, false, mutator.keyValues(sentence), label) }
    }
    println("${claims.count { it.isCorrect }} juiste en ${claims.count { !it.isCorrect }} foute beweringen (${claims.count { !it.isCorrect && it.mutation.startsWith("JAAR") }} jaar, ${claims.count { !it.isCorrect && it.mutation.startsWith("NAAM") }} naam). Kasboek: $${f(ledger.spentUsd, 3)} van $${f(ledger.maxUsd, 2)}.\n")

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val texts = claims.flatMap { it.sourceIds }.distinct().associateWith { id ->
            database.withConnection { c -> c.prepareStatement("SELECT id, title, publication_date, original_text FROM ${props.setting("speed.schema")}.documents WHERE id = ?").use { s -> s.setString(1, id); s.executeQuery().use { r -> r.next(); Document(r.getString(1), r.getString(2), r.getString(3), r.getString(4)) } } }
        }
        val pool6 = Executors.newFixedThreadPool(6)
        checkers.forEach { (tier, model) ->
            val checker = LlmClaimChecker(client(model))
            val results = claims.map { claim -> pool6.submit<Pair<TestClaim, nl.robbertvdzon.hkh.zoek.eindtest.ClaimCheck?>> {
                try { claim to checker.check(claim.text, claim.sourceIds.map { texts.getValue(it) }) } catch (e: BudgetExceededException) { claim to null }
            } }.map { it.get() }
            val done = results.filter { it.second != null }
            val correct = done.filter { it.first.isCorrect }
            val wrong = done.filter { !it.first.isCorrect }
            val caught = wrong.filter { it.second!!.verdict != ClaimVerdict.SUPPORTED && it.second!!.verdict != ClaimVerdict.UNREADABLE }
            val falseAlarm = correct.filter { it.second!!.verdict == ClaimVerdict.CONTRADICTED || it.second!!.verdict == ClaimVerdict.NOT_FOUND }
            // Een correctie is goed als alle waarden uit de juiste bewering erin staan en (bij foute bewering) de foute waarde er niet meer in.
            fun good(claim: TestClaim, correction: String?) = correction != null && claim.keyValues.all { it in correction }
            val correctedWrong = caught.filter { it.second!!.correction != null }
            val goodCorrections = correctedWrong.count { good(it.first, it.second!!.correction) }
            val badCorrectionOfWrong = correctedWrong.size - goodCorrections
            val correctionsOfCorrect = falseAlarm.filter { it.second!!.correction != null }
            val newErrors = correctionsOfCorrect.count { !good(it.first, it.second!!.correction) }
            val times = done.map { it.second!!.usage?.durationMs ?: 0.0 }
            val cost = done.sumOf { it.second!!.usage?.costUsd ?: 0.0 }
            println("== $tier: ${model.substringAfter('/')} ==")
            println("  fouten ontdekt: ${pct(caught.size, wrong.size)}; waarvan jaar ${pct(caught.count { it.first.mutation.startsWith("JAAR") }, wrong.count { it.first.mutation.startsWith("JAAR") })}, naam ${pct(caught.count { it.first.mutation.startsWith("NAAM") }, wrong.count { it.first.mutation.startsWith("NAAM") })}")
            println("  juiste beweringen onterecht afgekeurd: ${pct(falseAlarm.size, correct.size)}")
            println("  correcties bij ontdekte fouten: ${correctedWrong.size} gegeven, ${goodCorrections} goed, $badCorrectionOfWrong onjuist (nieuwe fout)")
            println("  correcties bij onterecht afgekeurde juiste beweringen: ${correctionsOfCorrect.size} gegeven, waarvan $newErrors die een juiste waarde wijzigen of weglaten (nieuwe fout)")
            println("  onleesbaar: ${done.count { it.second!!.verdict == ClaimVerdict.UNREADABLE }}; gem. tijd ${f(times.average() / 1000)} s; kosten $${f(cost, 3)} (${f(cost / done.size * 1000, 2)} per 1.000 beweringen: $${f(cost / done.size * 1000, 2)})")
            wrong.filter { it.second!!.verdict == ClaimVerdict.SUPPORTED }.take(3).forEach { println("    gemist: ${it.first.mutation} | ${it.first.text.take(110)}") }
        }
        pool6.shutdown()
        println("\nBesteed in totaal: $${f(ledger.spentUsd, 3)} van $${f(ledger.maxUsd, 2)}.")
    }
}
