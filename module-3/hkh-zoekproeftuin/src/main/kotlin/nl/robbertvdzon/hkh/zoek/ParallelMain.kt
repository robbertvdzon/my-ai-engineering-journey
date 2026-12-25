package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.HnswVectorSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.IndexedTrigramSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.route.impl.GraphServiceFactFinder
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.speed.impl.ParallelProgressiveSearch
import nl.robbertvdzon.hkh.zoek.speed.loadSpeedQuestions
import nl.robbertvdzon.hkh.zoek.vector.loadHnswSettings
import java.util.Locale

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 1) = String.format(NL, "%.${d}f", v)

// R9p stap 4: dezelfde zoekmachines na elkaar tegenover tegelijk, en de vier tijden:
// eerste zoekresultaat, eerste onderbouwd feit, alle zoekresultaten en totale responstijd (zonder taalmodel).
fun main() {
    val props = loadProperties("/zoekproeftuin.properties")
    val schema = props.setting("speed.schema")
    val hybridSettings = loadHybridSettings()
    val graphSettings = loadGraphSettings()
    val hnsw = loadHnswSettings()
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val questions = loadSpeedQuestions(database, schema).questions
        val embedding = createEmbeddingService(loadEmbeddingSettings())
        val graph = GraphComponents(graphSettings, database)
        val weights = hybridSettings.variant(graphSettings.hybridVariant).weights
        val engines = mapOf(
            "fts" to PostgresSearchEngine(database, schema = schema),
            "fuzzy" to IndexedTrigramSearchEngine(database, schema = schema, limit = hybridSettings.candidates, maxDocumentsPerTerm = props.setting("fuzzy.maximum.documenten").toInt()),
            "vector" to HnswVectorSearchEngine(database, embedding, hnsw.dimensions, hnsw.efSearch, schema = schema, limit = hybridSettings.candidates),
        )
        val components = weights.map { (label, weight) -> HybridComponent(label, engines.getValue(label), weight) }
        val finder = GraphServiceFactFinder(graph.service, graph.linker)

        val modes = listOf("Na elkaar" to false, "Tegelijk" to true).map { (label, parallel) ->
            label to ParallelProgressiveSearch(components, finder, hybridSettings.rrfK, hybridSettings.candidates, parallel)
        }
        println("| Uitvoering | Eerste zoekresultaat | Eerste onderbouwd feit | Alle zoekresultaten | Totale responstijd | p95 totaal |")
        println("|---|---:|---:|---:|---:|---:|")
        modes.forEach { (label, search) ->
            questions.take(8).forEach { search.search(it.query) }
            val outcomes = List(3) { questions.map { q -> search.search(q.query) } }.flatten()
            val facts = outcomes.mapNotNull { it.timeToFirstFactMs }
            val totals = outcomes.map { it.totalMs }.sorted()
            println(
                "| $label | ${f(outcomes.map { it.timeToFirstResultMs }.average())} ms | ${f(facts.average())} ms (bij ${f(facts.size * 100.0 / outcomes.size, 0)}% van de vragen) | " +
                    "${f(outcomes.map { it.timeToAllResultsMs }.average())} ms | ${f(totals.average())} ms | ${f(totals[(totals.size * 0.95).toInt()])} ms |",
            )
            if (parallel(label)) {
                val last = outcomes.takeLast(questions.size)
                println("\nGemiddelde tijd per bron bij tegelijk zoeken: " + last.flatMap { it.events }.groupBy { it.source }.entries.joinToString { "${it.key} ${f(it.value.map { e -> e.elapsedMs }.average())} ms" })
                println("Tijd tot eerste zoekresultaat per bron (welke bron was het eerst klaar met resultaten): " +
                    last.mapNotNull { o -> o.events.firstOrNull { it.results.isNotEmpty() }?.source }.groupingBy { it }.eachCount())
            }
        }
    }
}

private fun parallel(label: String) = label == "Tegelijk"
