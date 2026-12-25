package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.impl.IndexedTrigramSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresTrigramSearchEngine
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.speed.loadSpeedQuestions
import java.util.Locale

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 1) = String.format(NL, "%.${d}f", v)

// R9p stap 2: fuzzy search op het hele archief, origineel tegenover de versie die de trigramindex kan gebruiken.
// Controleert met EXPLAIN ANALYZE of de index gebruikt wordt, en of de resultaten gelijk zijn.
fun main() {
    val schema = loadProperties("/zoekproeftuin.properties").setting("speed.schema")
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val questions = loadSpeedQuestions(database, schema).questions
        val original = PostgresTrigramSearchEngine(database, schema = schema)
        val indexed = IndexedTrigramSearchEngine(database, schema = schema)
        val selective = IndexedTrigramSearchEngine(database, schema = schema, maxDocumentsPerTerm = loadProperties("/zoekproeftuin.properties").setting("fuzzy.maximum.documenten").toInt())

        val term = questions.first { it.query.zoektermen.isNotEmpty() }.query.zoektermen.first()
        println("EXPLAIN ANALYZE voor de term '$term' (drempel 0,6):")
        explain(database, "origineel", "SELECT d.id, CASE WHEN '$term' <% d.search_text THEN word_similarity('$term', d.search_text) ELSE 0 END AS score FROM $schema.documents d", true)
        explain(database, "met index", IndexedTrigramSearchEngine.sql(schema, "50").replace("?::text[]", "ARRAY['$term']").replace("LIMIT ?", "LIMIT 50"), false)

        fun time(engine: SearchEngine): Triple<Double, Double, List<List<String>>> {
            questions.take(5).forEach { engine.search(it.query) }
            val ids = mutableListOf<List<String>>()
            val samples = questions.flatMapIndexed { i, q ->
                List(2) { val t = System.nanoTime(); val r = engine.search(q.query); if (ids.size <= i) ids += r.map { it.document.id }; (System.nanoTime() - t) / 1_000_000.0 }
            }.sorted()
            return Triple(samples.average(), samples[(samples.size * 0.95).toInt().coerceAtMost(samples.size - 1)], ids)
        }

        val (avgO, p95O, idsO) = time(original)
        val (avgI, p95I, idsI) = time(indexed)
        val (avgS, p95S, idsS) = time(selective)
        if (System.getenv("ZOEK_FUZZY_DEBUG") == "ja") {
            questions.map { q -> q to (1..2).map { val t = System.nanoTime(); selective.search(q.query); (System.nanoTime() - t) / 1_000_000.0 }.average() }
                .sortedByDescending { it.second }.take(8).forEach { (q, ms) -> println("  ${f(ms)} ms  ${q.query.zoektermen}") }
        }
        val identical = idsO.indices.count { idsO[it].take(50) == idsI[it] }
        fun recall(ids: List<List<String>>, k: Int) = questions.indices.map { i -> questions[i].requiredSourceIds.count { it in ids[i].take(k) }.toDouble() / questions[i].requiredSourceIds.size }.average()
        println("\n| Fuzzy search (${questions.size} vragen, $schema) | Gem. tijd | p95 | Recall@10 | Recall@50 | Gem. aantal resultaten |")
        println("|---|---:|---:|---:|---:|---:|")
        println("| Origineel (volledige scan) | ${f(avgO)} ms | ${f(p95O)} ms | ${f(recall(idsO, 10), 3)} | ${f(recall(idsO, 50), 3)} | ${f(idsO.map { it.size }.average())} |")
        println("| Met trigramindex | ${f(avgI)} ms | ${f(p95I)} ms | ${f(recall(idsI, 10), 3)} | ${f(recall(idsI, 50), 3)} | ${f(idsI.map { it.size }.average())} |")
        println("| Met index, zonder niet-selectieve termen | ${f(avgS)} ms | ${f(p95S)} ms | ${f(recall(idsS, 10), 3)} | ${f(recall(idsS, 50), 3)} | ${f(idsS.map { it.size }.average())} |")
        println("\nIdentieke top 50 (zonder niet-selectieve termen): ${idsO.indices.count { idsO[it].take(50) == idsS[it] }}; top 10: ${idsO.indices.count { idsO[it].take(10) == idsS[it].take(10) }}")
        println("\nIdentieke top 50 bij $identical van ${questions.size} vragen.")
    }
}

private fun explain(database: nl.robbertvdzon.hkh.zoek.database.Database, label: String, sql: String, original: Boolean) {
    val lines = database.withConnection { c ->
        c.createStatement().use { s ->
            s.execute("SELECT set_config('pg_trgm.word_similarity_threshold', '0.6', false)")
            s.executeQuery("EXPLAIN (ANALYZE) $sql").use { r -> buildList { while (r.next()) add(r.getString(1)) } }
        }
    }
    println("  $label:")
    lines.filter { Regex("Scan|Execution Time|Rows Removed|Recheck").containsMatchIn(it) }.forEach { println("    ${it.trim()}") }
    if (original) println("    (de WHERE-filter ontbreekt: elk document wordt beoordeeld)")
}
