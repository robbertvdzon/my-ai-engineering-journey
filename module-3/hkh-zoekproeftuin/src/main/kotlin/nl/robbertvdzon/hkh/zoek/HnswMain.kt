package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.impl.HnswVectorSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.VectorSearchEngine
import nl.robbertvdzon.hkh.zoek.speed.loadSpeedQuestions
import nl.robbertvdzon.hkh.zoek.vector.impl.PostgresVectorIndexAdmin
import nl.robbertvdzon.hkh.zoek.vector.loadHnswSettings
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import java.util.Locale
import kotlin.random.Random

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 1) = String.format(NL, "%.${d}f", v)
private fun mb(bytes: Long) = f(bytes / 1_048_576.0)
private const val RANDOM_QUERIES = 300
private val EF_VALUES = listOf(10, 20, 40, 50, 100, 200, 400)

// R9p stap 1: exact vectorzoeken tegenover HNSW op alle documenten van het schema `speed.schema` (volledig: 19.985 records).
// Twee soorten vraagvectoren: (a) de vragen met gouden bronnen (echte vragen, via Ollama bge-m3) en (b) 300 willekeurige
// documentvectoren als vraag (alleen voor de overeenkomst met exact; geen gouden bronnen).
fun main() {
    val hnsw = loadHnswSettings()
    val schema = loadProperties("/zoekproeftuin.properties").setting("speed.schema")
    val embedding = createEmbeddingService(loadEmbeddingSettings())
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val admin = PostgresVectorIndexAdmin(database)
        val documents = database.withConnection { c -> c.createStatement().use { s -> s.executeQuery("SELECT count(*) FROM $schema.documents").use { it.next(); it.getLong(1) } } }
        println("Schema '$schema': $documents documenten; vectoren ${admin.tableBytes(schema) / 1_048_576} MB (tabel).")

        val speedQuestions = loadSpeedQuestions(database, schema)
        val questions = speedQuestions.questions
        println("${questions.size} vragen met gouden bronnen in dit schema (${speedQuestions.skipped} overgeslagen: bron staat niet in het archief).")
        val questionVectors = questions.map { embedding.embed(it.query.vraag) }
        val randomVectors = randomDocumentVectors(database, schema)

        val build = if (System.getenv("ZOEK_HNSW_BOUWEN") == "nee" && admin.exists(schema)) null else admin.build(schema, hnsw)
        println(
            if (build != null) "HNSW-index gebouwd (m=${hnsw.m}, ef_construction=${hnsw.efConstruction}, ${hnsw.maintenanceWorkMem}): ${f(build.milliseconds / 1000.0)} s, " +
                "index ${mb(build.sizeBytes)} MB naast ${mb(admin.tableBytes(schema))} MB aan vectoren.\n"
            else "HNSW-index bestond al: ${mb(admin.sizeBytes(schema))} MB.\n",
        )

        val exact = VectorSearchEngine(database, embedding, schema = schema, limit = 50)
        fun hnswEngine(ef: Int) = HnswVectorSearchEngine(database, embedding, hnsw.dimensions, ef, schema = schema, limit = 50)
        showPlans(database, schema, hnsw.dimensions, questionVectors.first())

        // Referentie: de exacte top 50 per vraagvector. De zoektijd van exact wordt apart gemeten (mediaan van 5).
        val vectors = questionVectors + randomVectors
        val exactResults = vectors.map { v -> exact.searchVector(v).map { it.document.id } }
        val exactTime = timeMs(vectors) { exact.searchVector(it) }

        println("| Zoekmethode | Zoektijd gem. (alleen database) | p95 | Overlap@10 met exact | Overlap@50 met exact | Recall@10 gouden bronnen | Recall@50 gouden bronnen |")
        println("|---|---:|---:|---:|---:|---:|---:|")
        println(row("Exact (alle vectoren)", exactTime, vectors.indices.map { exactResults[it] }, exactResults, questions, questionVectors.size))
        EF_VALUES.forEach { ef ->
            val engine = hnswEngine(ef)
            val results = vectors.map { v -> engine.searchVector(v).map { it.document.id } }
            val time = timeMs(vectors) { engine.searchVector(it) }
            println(row("HNSW ef_search=$ef", time, results, exactResults, questions, questionVectors.size))
        }
        println("\nOverlap = welk deel van de exacte top-k ook door HNSW teruggegeven is (gemiddeld over ${vectors.size} vraagvectoren); Recall op ${questions.size} vragen met gouden bronnen.")
        println("Bij ef_search onder 50 geeft de index minder dan 50 resultaten (iteratief scannen staat uit), dus Overlap@50 en Recall@50 zijn dan lager.")
        println("Embedden van de vraag (Ollama bge-m3) kost daarbovenop gemiddeld ${f(timeEmbedding(embedding, questions))} ms.")
    }
}

private fun randomDocumentVectors(database: nl.robbertvdzon.hkh.zoek.database.Database, schema: String): List<FloatArray> =
    database.withConnection { c ->
        c.createStatement().use { s ->
            s.executeQuery("SELECT embedding::text FROM $schema.document_embeddings WHERE hashtext(document_id) % ${19985 / RANDOM_QUERIES} = 0 LIMIT $RANDOM_QUERIES").use { r ->
                buildList { while (r.next()) add(r.getString(1).trim('[', ']').split(',').map { it.toFloat() }.toFloatArray()) }
            }
        }
    }

// Elke vector 3 keer gemeten (de eerste keer telt niet mee), per zoekactie de tijd; geeft gemiddelde en p95.
private fun timeMs(vectors: List<FloatArray>, block: (FloatArray) -> Any): Pair<Double, Double> {
    vectors.take(10).forEach { block(it) }
    val samples = vectors.flatMap { v -> List(3) { val t = System.nanoTime(); block(v); (System.nanoTime() - t) / 1_000_000.0 } }.sorted()
    return samples.average() to samples[(samples.size * 0.95).toInt().coerceAtMost(samples.size - 1)]
}

private fun timeEmbedding(embedding: nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService, questions: List<nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion>): Double {
    val texts = questions.take(20).map { it.query.vraag }
    texts.forEach { embedding.embed(it) }
    return texts.map { val t = System.nanoTime(); embedding.embed(it); (System.nanoTime() - t) / 1_000_000.0 }.average()
}

private fun row(
    name: String, time: Pair<Double, Double>, results: List<List<String>>, exact: List<List<String>>,
    questions: List<nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion>, questionCount: Int,
): String {
    fun overlap(k: Int) = results.indices.map { i -> val e = exact[i].take(k).toSet(); if (e.isEmpty()) 1.0 else results[i].take(k).count { it in e }.toDouble() / e.size }.average()
    fun recall(k: Int) = questions.indices.map { i -> val top = results[i].take(k).toSet(); questions[i].requiredSourceIds.count { it in top }.toDouble() / questions[i].requiredSourceIds.size }.average()
    return "| $name | ${f(time.first)} ms | ${f(time.second)} ms | ${f(overlap(10) * 100, 1)}% | ${f(overlap(50) * 100, 1)}% | ${f(recall(10), 3)} | ${f(recall(50), 3)} |"
}

// EXPLAIN ANALYZE: gebruikt PostgreSQL de index?
private fun showPlans(database: nl.robbertvdzon.hkh.zoek.database.Database, schema: String, dimensions: Int, vector: FloatArray) {
    val literal = vector.joinToString(",", "[", "]")
    fun plan(label: String, sql: String) {
        val lines = database.withConnection { c ->
            c.createStatement().use { s -> s.execute("SET hnsw.ef_search = 100"); s.executeQuery("EXPLAIN (ANALYZE, BUFFERS OFF) $sql").use { r -> buildList { while (r.next()) add(r.getString(1)) } } }
        }
        println("EXPLAIN ANALYZE $label:")
        lines.filter { it.contains("Scan") || it.contains("Sort") || it.contains("Execution Time") }.forEach { println("  ${it.trim()}") }
    }
    plan("exact", "SELECT e.document_id FROM $schema.document_embeddings e ORDER BY e.embedding <=> '$literal'::vector LIMIT 50")
    plan("HNSW", "SELECT e.document_id FROM $schema.document_embeddings e ORDER BY e.embedding::vector($dimensions) <=> '$literal'::vector($dimensions) LIMIT 50")
    println()
}
