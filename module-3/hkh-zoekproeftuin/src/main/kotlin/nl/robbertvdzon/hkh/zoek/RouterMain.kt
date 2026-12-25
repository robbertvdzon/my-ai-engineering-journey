package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.embedding.impl.createEmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.loadEmbeddingSettings
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import nl.robbertvdzon.hkh.zoek.hybrid.loadHybridSettings
import nl.robbertvdzon.hkh.zoek.impl.createOptimizedHybridSearch
import nl.robbertvdzon.hkh.zoek.route.QueryRoute
import nl.robbertvdzon.hkh.zoek.route.impl.GraphServiceFactFinder
import nl.robbertvdzon.hkh.zoek.route.impl.RoutedSearchService
import nl.robbertvdzon.hkh.zoek.route.impl.RuleBasedQueryRouter
import nl.robbertvdzon.hkh.zoek.route.loadRouterSettings
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import nl.robbertvdzon.hkh.zoek.speed.loadSpeedQuestions
import nl.robbertvdzon.hkh.zoek.speed.measureEngine
import nl.robbertvdzon.hkh.zoek.vector.loadHnswSettings
import java.util.Locale

private val NL = Locale.forLanguageTag("nl-NL")
private fun f(v: Double, d: Int = 1) = String.format(NL, "%.${d}f", v)

// R9p stap 3: de QueryRouter op het hele archief. Per route: hoeveel vragen, en hoe presteert de gekozen route tegenover altijd hybrid search?
// De graph bevat alleen de 104 geanalyseerde artikelen; alle vragen met gouden bronnen horen daar ook bij.
// Vereist de HNSW-index (HnswMain). Geen modelaanroepen: de route HYBRID_RAG levert alleen de bronnen, het antwoord schrijven valt erbuiten.
fun main() {
    val props = loadProperties("/zoekproeftuin.properties")
    val schema = props.setting("speed.schema")
    val hybridSettings = loadHybridSettings()
    val graphSettings = loadGraphSettings()
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val questions = loadSpeedQuestions(database, schema).questions
        val embedding = createEmbeddingService(loadEmbeddingSettings())
        val hybrid = createOptimizedHybridSearch(graphSettings.hybridVariant, hybridSettings, database, embedding, schema, loadHnswSettings(), props.setting("fuzzy.maximum.documenten").toInt())
        val graph = GraphComponents(graphSettings, database)
        val router = RuleBasedQueryRouter(loadRouterSettings())
        val routed = RoutedSearchService(router, GraphServiceFactFinder(graph.service, graph.linker), hybrid, database, schema)

        val always = measureEngine("Altijd hybrid", questions) { hybrid.search(it.query) }
        val answers = linkedMapOf<ReferenceQuestion, nl.robbertvdzon.hkh.zoek.route.RoutedAnswer>()
        val routedMeasurement = measureEngine("Met router", questions) { q -> routed.answer(q.query).also { answers[q] = it }.results }

        println("| Variant | Recall@10 | Precision@10 | Eerste is goed | Gem. tijd | p95 |")
        println("|---|---:|---:|---:|---:|---:|")
        listOf(always, routedMeasurement).forEach { println("| ${it.name} | ${f(it.recallAt10, 3)} | ${f(it.precisionAt10, 3)} | ${f(it.hitAt1, 2)} | ${f(it.meanMs)} ms | ${f(it.p95Ms)} ms |") }

        println("\nPer gekozen route (${questions.size} vragen):")
        println("| Route | Vragen | waarvan terugval | Recall@10 router | Recall@10 altijd hybrid | Eerste goed router | Eerste goed hybrid | Tijd router | Tijd hybrid |")
        println("|---|---:|---:|---:|---:|---:|---:|---:|---:|")
        QueryRoute.entries.forEach { route ->
            val idx = questions.indices.filter { answers.getValue(questions[it]).decision.route == route }
            if (idx.isEmpty()) { println("| $route | 0 | | | | | | | |"); return@forEach }
            fun recall(m: nl.robbertvdzon.hkh.zoek.speed.EngineMeasurement) = idx.map { i -> questions[i].requiredSourceIds.count { it in m.resultsPerQuestion[i].take(10).map { r -> r.document.id } }.toDouble() / questions[i].requiredSourceIds.size }.average()
            fun hit(m: nl.robbertvdzon.hkh.zoek.speed.EngineMeasurement) = idx.map { i -> if (m.resultsPerQuestion[i].firstOrNull()?.document?.id in questions[i].requiredSourceIds) 1.0 else 0.0 }.average()
            val fallbacks = idx.count { answers.getValue(questions[it]).fellBack }
            println("| $route | ${idx.size} | $fallbacks | ${f(recall(routedMeasurement), 2)} | ${f(recall(always), 2)} | ${f(hit(routedMeasurement), 2)} | ${f(hit(always), 2)} | ${f(idx.map { routedMeasurement.millisPerQuestion[it] }.average())} ms | ${f(idx.map { always.millisPerQuestion[it] }.average())} ms |")
        }

        println("\nBeslissingen per vraag:")
        questions.forEach { q -> answers.getValue(q).let { println("  [${it.decision.route}${if (it.fellBack) "→terugval" else ""}] ${q.query.vraag.take(80)}  (${it.decision.reason})") } }

        println("\nVerbindingsvragen (graph path finding):")
        listOf(
            "Hoe zijn de familie Koedijk en NUON verbonden?",
            "Wat is de verbinding tussen Rendorpplein 4 en NUON?",
            "Hoe zijn Maerelaan 1 en 3 en Mellema verbonden?",
            "Hoe zijn J. Veld en Kade 12 verbonden?",
            "Wat is de verbinding tussen Izaak Jan Kranendonk en Rijksstraatweg 219?",
            "Hoe hangen Gerard van Tunen en Kasteel Assumburg samen?",
        ).forEach { text ->
            val query = SearchQuery(text, emptyList())
            println("  gekoppeld: " + graph.linker.link(query).joinToString { "${it.phrase}→${it.match.entity.id}:${it.match.entity.name}(${it.match.score})" })
            val a = routed.answer(query)
            println("  ${a.decision.route}→${a.usedRoute} in ${f(a.elapsedMs)} ms: $text")
            a.facts.forEach { println("      ${it.text} [${it.documentIds.joinToString()}]") }
        }
    }
}
