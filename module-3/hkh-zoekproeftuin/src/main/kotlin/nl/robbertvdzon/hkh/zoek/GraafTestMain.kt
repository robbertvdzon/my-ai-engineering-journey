package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.analysis.ExtractedFact
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.graph.CandidateStatus
import nl.robbertvdzon.hkh.zoek.graph.KnowledgeGraphService
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import java.util.Locale
import kotlin.system.exitProcess

private val DUTCH = Locale.forLanguageTag("nl-NL")
private var failures = 0

private fun check(name: String, condition: Boolean, detail: String = "") {
    if (!condition) failures++
    println("  ${if (condition) "OK    " else "FOUT  "} $name${if (detail.isNotEmpty()) " — $detail" else ""}")
}

private fun fact(subject: String, relation: String, objectValue: String, year: Int? = null, evidence: String, certainty: String = "certain") =
    ExtractedFact(subject, relation, objectValue, year, certainty, evidence)

private fun analysis(vararg facts: ExtractedFact) = DocumentAnalysis("", emptyList(), facts.toList())

// R8p stap 6, deel 1: de testgevallen uit de opdracht op een kleine verzonnen graph waarvan het juiste antwoord vaststaat.
// De verzonnen bronnen (A1 t/m A10) zijn bewust zo gemaakt dat elk geval er precies één keer in voorkomt.
private fun syntheticAnalyses(): Map<String, DocumentAnalysis> = mapOf(
    "A1" to analysis(
        fact("Jan de Vries", "was eigenaar van", "Bakkerij De Molen", 1954, "Jan de Vries was vanaf 1954 eigenaar van Bakkerij De Molen."),
        fact("Jan de Vries", "is geboren op", "12-03-1920", 1920, "Jan de Vries werd geboren op 12-03-1920."),
    ),
    "A2" to analysis(
        fact("Bakkerij De Molen", "gevestigd aan", "Kerkstraat 12", null, "Bakkerij De Molen is gevestigd aan de Kerkstraat 12."),
        fact("Jan de Vries", "is geboren op", "12-03-1920", 1920, "De bakker Jan de Vries is geboren op 12-03-1920."),
    ),
    "A3" to analysis(fact("Kerkstraat 12", "gebouwd in", "1920", 1920, "Het pand Kerkstraat 12 is gebouwd in 1920.")),
    "A4" to analysis(fact("Kerkstraat 12", "gebouwd in", "1925", 1925, "Het pand Kerkstraat 12 is gebouwd in 1925.", "uncertain")),
    "A5" to analysis(
        fact("Jan de Vries", "is geboren op", "03-07-1951", 1951, "Jan de Vries werd geboren op 03-07-1951."),
        fact("Jan de Vries", "had als beroep", "leraar", null, "Jan de Vries was leraar."),
    ),
    "A6" to analysis(
        fact("Nicolaas Henneman", "had als beroep", "fotograaf", null, "Nicolaas Henneman was fotograaf."),
        fact("Henneman", "woonde in", "Heemskerk", null, "Henneman woonde in Heemskerk."),
        fact("N. Henneman", "heeft ISSN", "0923-6562", null, "N. Henneman, ISSN 0923-6562."),
    ),
    "A7" to analysis(fact("N. Henneman", "was van beroep", "fotograaf", null, "N. Henneman was fotograaf van beroep.")),
    "A8" to analysis(fact("Bakkerij De Molen", "was gevestigd aan", "Kerkstraat 12", null, "In 1960 stond Bakkerij De Molen aan de Kerkstraat 12.")),
    "A9" to analysis(fact("Piet Jansen", "woonde in", "Beverwijk", null, "Piet Jansen woonde in Beverwijk.")),
    "A10" to analysis(fact("Piet Jansen", "was eigenaar van", "Café Flora", null, "Piet Jansen was eigenaar van Café Flora.")),
)

private fun syntheticTests(graph: KnowledgeGraphService) {
    println("\n=== Verzonnen graph: de zes testgevallen uit de opdracht ===")

    println("\n1. Meerdere bronnen voor hetzelfde feit")
    val bakery = graph.findEntities("Bakkerij De Molen", 1.0).single()
    val address = graph.findRelations(bakery.id).single { it.typeId == "GEVESTIGD_AAN" }
    val sources = graph.findEvidence(address.id).map { it.documentId }.sorted()
    check("A2 en A8 geven één relatie met twee bewijsstukken", address.evidenceCount == 2 && sources == listOf("A2", "A8"), "bronnen $sources")
    check("beide formuleringen zijn als GEVESTIGD_AAN herkend", address.typeId == "GEVESTIGD_AAN")

    println("\n2. Twee personen met dezelfde naam")
    val vries = graph.findEntities("Jan de Vries", 1.0)
    val born = vries.associate { it.id to graph.findRelations(it.id).filter { r -> r.typeId == "GEBOREN_OP" }.map { r -> r.objectValue } }
    check("twee afzonderlijke entiteiten (1920 en 1951)", vries.size == 2, born.values.toString())
    check("de bronnen A1 en A2 zijn samengevoegd (zelfde geboortedatum)", vries.any { graph.findDocuments(it.id).sorted() == listOf("A1", "A2") })
    val link = graph.findCandidateLinks(vries.first().id).firstOrNull()
    check("tegenbewijs is bewaard als afgewezen kandidaat", link?.status == CandidateStatus.REJECTED, link?.reason.orEmpty())
    val jansen = graph.findEntities("Piet Jansen", 1.0)
    check("gelijke naam zonder bevestigend gegeven blijft apart met open kandidaat", jansen.size == 2 && graph.findCandidateLinks(jansen[0].id).any { it.status == CandidateStatus.OPEN })

    println("\n3. Alternatieve namen voor dezelfde persoon")
    val henneman = graph.findEntities("Nicolaas Henneman", 1.0)
    check("Nicolaas Henneman, N. Henneman en Henneman zijn één entiteit", henneman.size == 1, graph.findAliases(henneman.first().id).joinToString { it.alias })
    check("de bronnen A6 en A7 zijn samengevoegd door het gelijke beroep", graph.findDocuments(henneman.first().id).sorted() == listOf("A6", "A7"))
    check("zoeken op 'Henneman' en 'N. Henneman' vindt dezelfde entiteit", graph.findEntities("Henneman").map { it.id } == henneman.map { it.id } && graph.findEntities("N. Henneman").first().id == henneman.first().id)

    println("\n4. Tegenstrijdige jaartallen")
    val contradictions = graph.findContradictions()
    val buildYears = contradictions.singleOrNull { it.relationTypeId == "GEBOUWD_IN" }
    check("het bouwjaar van Kerkstraat 12 (1920 en 1925) is een tegenspraak", buildYears != null && buildYears.subject.name == "Kerkstraat 12", buildYears?.claims?.joinToString { "${it.value} (${it.documentIds.joinToString()})" }.orEmpty())
    check("de twee geboortedatums van de twee Jan de Vries zijn géén tegenspraak (andere personen)", contradictions.none { it.relationTypeId == "GEBOREN_OP" })
    check("onzekerheid is bewaard", graph.findRelations(buildYears!!.subject.id).filter { it.typeId == "GEBOUWD_IN" }.map { it.certainty }.toSet() == setOf("certain", "uncertain"))

    println("\n5. Relaties volgen over meerdere entiteiten")
    val jan = vries.first { graph.findDocuments(it.id).size == 2 }
    val street = graph.findEntities("Kerkstraat 12", 1.0).single()
    val path = graph.findPath(jan.id, street.id, 3)
    check("pad Jan de Vries → Bakkerij De Molen → Kerkstraat 12 heeft twee stappen", path.map { it.typeId } == listOf("EIGENAAR_VAN", "GEVESTIGD_AAN"), path.joinToString { it.typeId })
    check("binnen 1 stap: alleen de bakkerij", graph.findRelatedEntities(jan.id, 1).map { it.name } == listOf("Bakkerij De Molen"))
    check("binnen 2 stappen: ook Kerkstraat 12", graph.findRelatedEntities(jan.id, 2).map { it.name }.toSet() == setOf("Bakkerij De Molen", "Kerkstraat 12"))
    check("via Kerkstraat 12 het bouwjaar vinden (multi-hop antwoord)", graph.findRelations(street.id).any { it.typeId == "GEBOUWD_IN" && it.objectValue == "1920" })

    println("\n6. Feiten rechtstreeks ophalen met bronverwijzing")
    val owner = graph.findRelations(jan.id).single { it.typeId == "EIGENAAR_VAN" }
    val evidence = graph.findEvidence(owner.id).single()
    check("eigenaar sinds 1954 met bron en letterlijk bewijs", owner.validFrom == 1954 && evidence.documentId == "A1" && evidence.evidence.contains("1954"), "${evidence.documentId}: \"${evidence.evidence}\"")
}

private fun realTests(graph: KnowledgeGraphService) {
    println("\n=== Echte graph (104 analyses): dezelfde gevallen op de echte data ===")
    println("\n1. Meerdere bronnen voor hetzelfde feit")
    val address = graph.findEntities("Rijksstraatweg 219", 1.0).firstOrNull()
    if (address != null) {
        graph.findRelations(address.id).filter { it.evidenceCount > 1 }.take(3).forEach { r ->
            println("  ${r.typeId} ${r.objectValue ?: graph.getEntity(r.objectEntityId!!)?.name} — ${graph.findEvidence(r.id).map { it.documentId }.joinToString()}")
        }
    }
    println("\n2. Twee personen met dezelfde naam (J. Veld: de bakkerijbezoeker in F1 en de trainer in F3)")
    graph.findEntities("J. Veld", 1.0).forEach { e ->
        println("  ${e.id} ${e.name} bronnen ${graph.findDocuments(e.id)} status ${e.reviewStatus} kandidaten ${graph.findCandidateLinks(e.id).map { "${it.status}/${"%.1f".format(Locale.US, it.score)}" }}")
    }
    check("J. Veld blijft twee entiteiten met een open kandidaat", graph.findEntities("J. Veld", 1.0).size == 2)

    println("\n3. Alternatieve namen")
    graph.findEntityMatches("Sjaak Kranendonk", 0.85).take(3).forEach { m ->
        println("  '${m.matchedName}' → ${m.entity.name} (score ${"%.2f".format(Locale.US, m.score)}, bronnen ${graph.findDocuments(m.entity.id)})")
    }
    check("Sjaak Kranendonk vindt Izaak Jan Kranendonk in drie bronnen", graph.findEntities("Sjaak Kranendonk", 0.85).any { it.name == "Izaak Jan Kranendonk" && it.documentCount == 3 })
    check("Gerard van Tunen vindt Gerardus van Tunen", graph.findEntities("Gerard van Tunen", 0.85).any { it.name == "Gerardus van Tunen" })

    println("\n4. Tegenstrijdige jaartallen")
    val contradictions = graph.findContradictions()
    println("  ${contradictions.size} tegenspraken in de echte data")
    contradictions.take(5).forEach { c -> println("  ${c.subject.name} ${c.relationTypeId}: ${c.claims.joinToString(" tegenover ") { "${it.value} (${it.documentIds.joinToString()})" }}") }

    println("\n5. Relaties volgen")
    val kranendonk = graph.findEntities("Izaak Jan Kranendonk", 1.0).first()
    val molen = graph.findEntities("Bakkerij De Molen", 1.0).first()
    println("  vanaf ${molen.name}:")
    graph.findConnections(molen.id, 2).take(8).forEach { println("    afstand ${it.distance}: ${it.entity.typeId} ${it.entity.name}") }
    val veld = graph.findEntities("J. Veld", 1.0).first()
    val path = graph.findPath(veld.id, graph.findEntities("Kade 12", 1.0).first().id, 3)
    println("  pad ${veld.name} → Kade 12: " + path.joinToString(" → ") { r -> "${r.typeId}(${graph.getEntity(r.objectEntityId!!)?.name})" })

    println("\n6. Feiten met bronverwijzing (Izaak Jan Kranendonk)")
    graph.findRelations(kranendonk.id).take(6).forEach { r ->
        val e = graph.findEvidence(r.id).first()
        println("  ${r.typeId.padEnd(14)} ${r.objectValue ?: graph.getEntity(r.objectEntityId!!)?.name} [${r.certainty}] ${e.documentId}: \"${e.evidence.take(70)}\"")
    }
}

private fun timings(graph: KnowledgeGraphService) {
    println("\n=== Zoektijd (mediaan van 30 aanroepen, na een opwarmronde) ===")
    val kranendonk = graph.findEntities("Izaak Jan Kranendonk", 1.0).first().id
    val relationId = graph.findRelations(kranendonk).first().id
    val heemskerk = graph.findEntities("Heemskerk", 1.0).first().id
    val other = graph.findEntities("Mariakerk", 1.0).firstOrNull()?.id ?: kranendonk
    fun measure(name: String, block: () -> Any) {
        repeat(5) { block() }
        val times = (1..30).map { val t = System.nanoTime(); block(); (System.nanoTime() - t) / 1_000_000.0 }.sorted()
        println("  ${name.padEnd(44)} ${String.format(DUTCH, "%6.1f", times[times.size / 2])} ms")
    }
    measure("findEntities (exacte naam)") { graph.findEntities("Izaak Jan Kranendonk", 0.85) }
    measure("findEntities (achternaam)") { graph.findEntities("Kranendonk", 0.85) }
    measure("findEntities (fuzzy schrijfwijze)") { graph.findEntities("Izak Jan Kranendonck", 0.6) }
    measure("findRelations") { graph.findRelations(kranendonk) }
    measure("findEvidence") { graph.findEvidence(relationId) }
    measure("findRelatedEntities diepte 1") { graph.findRelatedEntities(kranendonk, 1) }
    measure("findRelatedEntities diepte 2") { graph.findRelatedEntities(kranendonk, 2) }
    measure("findRelatedEntities diepte 3") { graph.findRelatedEntities(kranendonk, 3) }
    measure("findRelatedEntities vanaf Heemskerk (hub), diepte 2") { graph.findRelatedEntities(heemskerk, 2) }
    measure("findPath") { graph.findPath(kranendonk, other, 3) }
    measure("findContradictions") { graph.findContradictions() }
}

fun main() {
    val settings = loadGraphSettings()
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val test = GraphComponents(settings, database, "graaftest")
        val content = test.builder.build(syntheticAnalyses())
        test.store.replace(test.ontology, content)
        test.store.addFuzzyCandidates(settings.fuzzyThreshold, settings.fuzzyTypes)
        syntheticTests(test.service)

        val real = GraphComponents(settings, database)
        realTests(real.service)
        timings(real.service)
    }
    println("\n${if (failures == 0) "Alle controles geslaagd." else "$failures controle(s) mislukt."}")
    if (failures > 0) exitProcess(1)
}
