package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.cache.impl.CachingEmbeddingService
import nl.robbertvdzon.hkh.zoek.cache.impl.CachingSearchEngine
import nl.robbertvdzon.hkh.zoek.cache.impl.PostgresIndexVersionProvider
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.HybridSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.IndexedTrigramSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.createOptimizedHybridSearch
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.speed.loadSpeedQuestions
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization
import nl.robbertvdzon.hkh.zoek.vector.loadHnswSettings
import java.util.Locale

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 2) = String.format(NL, "%.${d}f", v)
private fun <T> timed(block: () -> T): Pair<T, Double> { val t = System.nanoTime(); val r = block(); return r to (System.nanoTime() - t) / 1_000_000.0 }

// R9p stap 5: caching van vraagvectoren en zoekresultaten, en de test dat een gewijzigde index geen verouderde resultaten geeft.
fun main() {
    val props = loadProperties("/zoekproeftuin.properties")
    val schema = props.setting("speed.schema")
    val ttl = props.setting("cache.index.ttl.ms").toLong()
    val hybridSettings = loadHybridSettings()
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val questions = loadSpeedQuestions(database, schema).questions
        val rawEmbedding = createEmbeddingService(loadEmbeddingSettings())

        println("== 1. Vraagembeddings (${questions.size} vragen) ==")
        val embedding = CachingEmbeddingService(rawEmbedding)
        questions.take(5).forEach { embedding.embed(it.query.vraag) }
        val (_, newMs) = timed { questions.drop(5).forEach { embedding.embed(it.query.vraag) } }
        val (_, againMs) = timed { questions.drop(5).forEach { embedding.embed(it.query.vraag) } }
        val n = questions.size - 5
        println("  nieuwe vraag: ${f(newMs / n)} ms per vraag; dezelfde vraag opnieuw: ${f(againMs / n, 3)} ms per vraag; treffers ${embedding.cache.hits}, missers ${embedding.cache.misses}")

        println("\n== 2. Zoekresultaten, hele archief ($schema) ==")
        val versions = PostgresIndexVersionProvider(database, schema, ttl)
        val (fingerprint, fingerprintMs) = timed { versions.version() }
        println("  vingerafdruk van de index: $fingerprint, berekend in ${f(fingerprintMs, 1)} ms (herberekend hooguit elke $ttl ms)")
        val hybrid = createOptimizedHybridSearch("C", hybridSettings, database, embedding, schema, loadHnswSettings(), props.setting("fuzzy.maximum.documenten").toInt())
        val cached = CachingSearchEngine(hybrid, versions)
        val (first, firstMs) = timed { questions.map { cached.search(it.query) } }
        val (second, secondMs) = timed { questions.map { cached.search(it.query) } }
        println("  nieuwe vraag: ${f(firstMs / questions.size, 1)} ms per vraag; dezelfde vraag opnieuw: ${f(secondMs / questions.size, 3)} ms per vraag; " +
            "resultaten gelijk bij ${questions.indices.count { first[it].map { r -> r.document.id } == second[it].map { r -> r.document.id } }} van ${questions.size}")

        println("\n== 3. Dezelfde vraag nadat de index is gewijzigd (testschema cachetest) ==")
        val testSchema = "cachetest"
        val base = database.withConnection { c ->
            c.createStatement().use { s ->
                s.executeQuery("SELECT id, title, publication_date, original_text FROM $schema.documents ORDER BY id LIMIT 60").use { r ->
                    buildList { while (r.next()) add(Document(r.getString(1), r.getString(2), r.getString(3), r.getString(4))) }
                }
            }
        }
        val indexer = PostgresSearchIndexer(database)
        val indexSettings = SearchIndexSettings(schema = testSchema, textSearchConfig = "dutch", normalizer = NoNormalization())
        indexer.build(indexSettings, base)
        val unique = "kwartsmolen"
        val query = SearchQuery("Wat is er bekend over de $unique?", listOf(unique))
        val testEngine = HybridSearchEngine(
            listOf(HybridComponent("fts", PostgresSearchEngine(database, schema = testSchema), 1.0), HybridComponent("fuzzy", IndexedTrigramSearchEngine(database, schema = testSchema), 1.0)),
            hybridSettings.rrfK, hybridSettings.candidates, "test fts+fuzzy",
        )
        val safe = CachingSearchEngine(testEngine, PostgresIndexVersionProvider(database, testSchema, 0))
        val naive = CachingSearchEngine(testEngine, null)
        val before = listOf(safe, naive).map { it.search(query).size }
        println("  vóór de wijziging: met versiecontrole ${before[0]} resultaten, zonder versiecontrole ${before[1]} resultaten (woord '$unique' staat nergens)")
        val changed = base.mapIndexed { i, d -> if (i == 3) d.copy(tekst = d.tekst + " Bij de $unique stond een oude pomp.") else d }
        indexer.build(indexSettings, changed)
        val after = listOf(safe, naive).map { e -> e.search(query).map { it.document.id } }
        println("  ná de wijziging: met versiecontrole ${after[0].size} resultaten (${after[0].firstOrNull()}), zonder versiecontrole ${after[1].size} resultaten")
        check(after[0] == listOf(changed[3].id)) { "Met versiecontrole moet het gewijzigde document gevonden worden" }
        check(after[1].isEmpty()) { "De naïeve cache hoort hier verouderd te zijn" }
        println("  de cache met versiecontrole is niet verouderd; de naïeve cache wel (dat was de bedoeling van de test).")
        database.withConnection { c -> c.createStatement().use { it.execute("DROP SCHEMA $testSchema CASCADE") } }
        println("\nAlle controles geslaagd.")
    }
}
