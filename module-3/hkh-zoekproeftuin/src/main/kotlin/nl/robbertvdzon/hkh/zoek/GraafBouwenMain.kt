package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.graph.CandidateStatus
import nl.robbertvdzon.hkh.zoek.graph.MentionResolution
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.impl.loadGraphSourceAnalyses
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// R8p stap 2 en 3: bouwt de knowledge graph uit de opgeslagen R7-analyses (geen modelaanroepen) en schrijft hem naar PostgreSQL
// (schema graaf, te wijzigen met ZOEK_GRAAF_SCHEMA; analysevariant met ZOEK_GRAAF_ANALYSE=C|D). Een bouwrun vervangt de hele graph.
fun main() {
    val settings = loadGraphSettings()
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val components = GraphComponents(settings, database)
        val analyses = loadGraphSourceAnalyses(settings, loadAnalysisSettings(), database)

        val content = components.builder.build(analyses)
        val storeStart = System.nanoTime()
        components.store.replace(components.ontology, content)
        val fuzzy = components.store.addFuzzyCandidates(settings.fuzzyThreshold, settings.fuzzyTypes)
        val storeMs = (System.nanoTime() - storeStart) / 1_000_000

        val report = content.report
        println("Graph gebouwd uit ${report.documents} analyses (variant ${settings.analysisVariant}, schema ${settings.schema}).")
        println("  feiten: ${report.facts}, overgeslagen (waarde als onderwerp of leeg object): ${report.skippedFacts}, object bleek waarde: ${report.objectsCoercedToValue}")
        println("  entiteiten: ${content.entities.size}, aliassen: ${content.aliases.size}, relaties: ${content.relations.size}, bewijsstukken: ${content.evidence.size}, vermeldingen: ${content.mentions.size}")
        println("  bouwen ${report.milliseconds} ms, opslaan en fuzzy kandidaten $storeMs ms")

        val multi = content.relations.count { it.evidenceCount > 1 }
        println("  relaties met meer dan één bewijsstuk: $multi (hoogste: ${content.relations.maxOf { it.evidenceCount }})")
        println("  vermeldingen: " + MentionResolution.entries.joinToString(", ") { r -> "${r.name.lowercase()} ${content.mentions.count { it.resolution == r }}" })
        println("  kandidaatkoppelingen: " + CandidateStatus.entries.joinToString(", ") { s -> "${s.name.lowercase()} ${content.candidateLinks.count { it.status == s }}" } + ", fuzzy nieuw: $fuzzy")
        println("  entiteiten met meerdere bronnen: ${content.entities.count { it.documentCount > 1 }}, nog te beoordelen: ${content.entities.count { it.reviewStatus.name == "NEEDS_REVIEW" }}")

        println("\nEntiteiten per type:")
        report.entitiesByType.entries.sortedByDescending { it.value }.forEach { println("  ${it.key.padEnd(14)} ${it.value}") }
        println("\nRelaties per type:")
        report.relationsByType.entries.sortedByDescending { it.value }.take(14).forEach { println("  ${it.key.padEnd(18)} ${it.value}") }

        println("\nEntiteiten uit meerdere bronnen (samengevoegd):")
        content.entities.filter { it.documentCount > 1 }.sortedByDescending { it.documentCount }.take(25).forEach {
            println("  ${it.documentCount}× ${it.typeId.padEnd(12)} ${it.name.take(42).padEnd(42)} ${it.note.orEmpty().take(90)}")
        }
        println("\nKandidaatkoppelingen:")
        val names = content.entities.associateBy { it.id }
        content.candidateLinks.sortedByDescending { it.score }.take(30).forEach {
            println("  ${it.status.name.padEnd(8)} ${"%.2f".format(Locale.US, it.score)}  ${names.getValue(it.entityAId).name.take(28).padEnd(28)} ~ ${names.getValue(it.entityBId).name.take(28).padEnd(28)} ${it.method}: ${it.reason.take(60)}")
        }
        println("\nAliassen:")
        content.aliases.take(25).forEach { println("  ${names.getValue(it.entityId).name.take(30).padEnd(30)} = ${it.alias.take(34).padEnd(34)} ${it.method} (${it.documentId})") }
    }
}
