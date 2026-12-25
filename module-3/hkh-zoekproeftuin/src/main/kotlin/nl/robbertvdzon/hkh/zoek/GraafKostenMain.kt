package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.analysis.impl.PostgresAnalysisStore
import nl.robbertvdzon.hkh.zoek.analysis.impl.RegressionAnalysisCostEstimator
import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.graph.CandidateStatus
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.impl.loadGraphSourceAnalyses
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")
private fun f(value: Double, digits: Int = 1) = String.format(DUTCH, "%.${digits}f", value)
private fun usd(value: Double) = "$" + String.format(Locale.US, "%.2f", value)

// R8p stap 7: kostenraming voor het verwerken van alle records tot knowledge graph.
//  1. Feitextractie: gemeten en geëxtrapoleerd door RegressionAnalysisCostEstimator (R7p); dit is de enige post met echte kosten.
//  2. Ontologie-inventarisatie en entity resolution met regels: geen modelaanroepen; hier gemeten hoe de rekentijd en de opslag
//     groeien door de 104 analyses te vermenigvuldigen tot een graph van duizenden artikelen.
//  3. Optionele modelstappen (kandidaatkoppelingen beoordelen, onbekende woorden indelen): aantallen uit de proefset opgeschaald,
//     kosten bij de prijzen van de modellen uit R7p. Deze stappen zijn niet uitgevoerd.
fun main() {
    val graphSettings = loadGraphSettings()
    val analysisSettings = loadAnalysisSettings()
    val all = TsvArchiveLoader(loadArchiveSettings().copy(perCollection = Int.MAX_VALUE)).load()
    println("Hele archief: ${all.size} records.\n")

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val estimates = RegressionAnalysisCostEstimator(PostgresAnalysisStore(database, analysisSettings.schema), analysisSettings).estimate(all, AnalysisMode.COMBINED)
        val sample = loadGraphSourceAnalyses(graphSettings, analysisSettings, database)
        val sampleFacts = sample.values.sumOf { it.facts.size }

        println("1. Feitextractie voor alle records (R7p-metingen, COMBINED)")
        println("| Model | Kosten | Tijd (sequentieel) | Geschatte feiten |")
        println("|---|---:|---:|---:|")
        estimates.forEach { e ->
            println("| ${e.variantId} ${e.model.substringAfterLast('/')} | ${e.totalCostUsd?.let { usd(it) } ?: "$0 (lokaal)"} | ${e.totalHours?.let { f(it) + " uur" } ?: "?"} | ${e.totalFacts?.let { f(it, 0) }} |")
        }

        val variantFacts = estimates.firstOrNull { it.variantId == graphSettings.analysisVariant }?.totalFacts ?: (sampleFacts * all.size / sample.size.toDouble())
        println("\n2. Graph bouwen met regels (geen modelaanroepen), gemeten op een vermenigvuldigde proefset")
        val scale = scaleTest(graphSettings, database, sample)
        println("| Artikelen | Feiten | Entiteiten | Relaties | Bouwtijd | Opslaan | Grootte graph | Open kandidaten |")
        println("|---:|---:|---:|---:|---:|---:|---:|---:|")
        scale.forEach { println("| ${it.documents} | ${it.facts} | ${it.entities} | ${it.relations} | ${it.buildMs} ms | ${it.storeMs} ms | ${f(it.sizeBytes / 1_048_576.0)} MB | ${it.openCandidates} |") }
        val last = scale.last()
        val previous = scale[scale.size - 2]
        val factor = variantFacts / last.facts
        // Opslaan groeit sneller dan lineair (de fuzzy zoektocht vergelijkt namen onderling): macht uit de laatste twee metingen.
        val exponent = Math.log(last.storeMs.toDouble() / previous.storeMs) / Math.log(last.facts.toDouble() / previous.facts)
        println(
            "\nExtrapolatie naar ${all.size} records (${f(variantFacts, 0)} feiten, factor ${f(factor, 1)} op de grootste meting): bouwen lineair ongeveer " +
                "${f(last.buildMs * factor / 1000, 0)} s; opslaan groeit met macht ${f(exponent, 1)} (laatste twee metingen), dus ongeveer " +
                "${f(last.storeMs * Math.pow(factor, exponent) / 60000, 0)} minuten; opslag ${f(last.sizeBytes * factor / 1_073_741_824.0, 1)} GB.",
        )
        println("De opslagtijd wordt gedomineerd door de fuzzy naamvergelijking; bij echt volume dient die per type en per eerste letters te worden begrensd of in de achtergrond te draaien.")
        val perDoc = scale.first()
        println("Bij de eerste meting (104 echte analyses): ${f(perDoc.entities.toDouble() / perDoc.facts, 2)} entiteiten per feit, ${f(perDoc.relations.toDouble() / perDoc.facts, 2)} relaties per feit.")

        println("\n3. Optionele modelstappen (niet uitgevoerd; opgeschaald uit de 104 artikelen)")
        val real = scale.first()
        val candidatesPerFact = real.openCandidates.toDouble() / real.facts
        val unknownPerFact = real.unknownEntities.toDouble() / real.facts
        val otherRelationsPerFact = real.otherRelations.toDouble() / real.facts
        val candidates = candidatesPerFact * variantFacts
        val unknowns = unknownPerFact * variantFacts
        val others = otherRelationsPerFact * variantFacts
        println("| Stap | Aantal | Tokens in/uit per aanroep | Kosten C (mistral-small) | Kosten D (claude-sonnet) |")
        println("|---|---:|---|---:|---:|")
        row("Open kandidaatkoppelingen beoordelen", candidates, 450, 40)
        row("ONBEKENDE entiteitsnamen indelen (per unieke naam)", unknowns * UNIQUE_SHARE, 120, 15)
        row("OVERIGE relatieteksten indelen (per unieke tekst)", others * UNIQUE_SHARE, 100, 15)
        println("\n(Aanname: ${f(UNIQUE_SHARE * 100, 0)}% van de onbekende namen en relatieteksten is uniek; in de proefset is dat ${f(uniqueShare(sample) * 100, 0)}% voor relatieteksten. De kandidaten groeien waarschijnlijk sneller dan lineair, omdat meer artikelen meer gelijknamige personen opleveren.)")
    }
}

// Aandeel unieke teksten bij het opschalen; voorzichtig hoog genomen.
private const val UNIQUE_SHARE = 0.7

private fun uniqueShare(analyses: Map<String, DocumentAnalysis>): Double {
    val facts = analyses.values.flatMap { it.facts }
    return facts.map { it.relation.trim().lowercase() }.distinct().size.toDouble() / facts.size
}

// Prijzen per miljoen tokens (R7p): C mistral-small-3.2 $0,075 / $0,20; D claude-sonnet-5.6 $2 / $10.
private fun row(name: String, count: Double, tokensIn: Int, tokensOut: Int) {
    val c = count * (tokensIn * 0.075 + tokensOut * 0.20) / 1_000_000
    val d = count * (tokensIn * 2.0 + tokensOut * 10.0) / 1_000_000
    println("| $name | ${f(count, 0)} | $tokensIn / $tokensOut | ${usd(c)} | ${usd(d)} |")
}

private data class ScaleResult(
    val documents: Int, val facts: Int, val entities: Int, val relations: Int, val buildMs: Long, val storeMs: Long, val sizeBytes: Long,
    val openCandidates: Int, val unknownEntities: Int, val otherRelations: Int,
)

// Bouwt de graph uit k keer de proefset (met andere document-ID's) in het schema graaftest en meet tijd en grootte.
// De kopieën bevatten dezelfde namen, dus er is meer koppelwerk dan bij echt verschillende artikelen; dat maakt de meting voorzichtig.
private fun scaleTest(settings: nl.robbertvdzon.hkh.zoek.graph.GraphSettings, database: Database, sample: Map<String, DocumentAnalysis>): List<ScaleResult> =
    listOf(1, 5, 20).map { copies ->
        val analyses = (1..copies).flatMap { copy -> sample.map { (id, analysis) -> (if (copies == 1) id else "$id#$copy") to analysis } }.toMap()
        val components = GraphComponents(settings, database, "graaftest")
        val content = components.builder.build(analyses)
        val start = System.nanoTime()
        components.store.replace(components.ontology, content)
        components.store.addFuzzyCandidates(settings.fuzzyThreshold, settings.fuzzyTypes)
        val storeMs = (System.nanoTime() - start) / 1_000_000
        val size = database.withConnection { c ->
            c.createStatement().use { s ->
                s.executeQuery("SELECT coalesce(sum(pg_total_relation_size(c.oid)), 0) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'graaftest' AND c.relkind IN ('r', 'i')").use { r -> r.next(); r.getLong(1) }
            }
        }
        ScaleResult(
            analyses.size, content.report.facts - content.report.skippedFacts, content.entities.size, content.relations.size, content.report.milliseconds, storeMs, size,
            content.candidateLinks.count { it.status == CandidateStatus.OPEN }, content.entities.count { it.typeId == "ONBEKEND" }, content.relations.count { it.typeId == "OVERIG" },
        )
    }
