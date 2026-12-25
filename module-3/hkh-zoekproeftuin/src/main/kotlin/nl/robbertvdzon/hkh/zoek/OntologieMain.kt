package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.graph.impl.GraphComponents
import nl.robbertvdzon.hkh.zoek.graph.impl.loadGraphSourceAnalyses
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// R8p stap 1: inventariseert de relatieteksten en entiteitsnamen in de opgeslagen analyses en laat zien hoeveel daarvan in de
// ontologie (src/main/resources/ontologie) past. Wat in OVERIG of ONBEKEND valt, is de lijst om de ontologie mee uit te breiden.
fun main() {
    val settings = loadGraphSettings()
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val components = GraphComponents(settings, database)
        val analyses = loadGraphSourceAnalyses(settings, loadAnalysisSettings(), database)
        val report = components.inventory.inventory(analyses)
        val ontology = components.ontology

        println("${report.documents} analyses, ${report.facts} feiten, ${report.distinctRelationTexts} verschillende relatieteksten.")
        println("Ontologie: ${ontology.entityTypes.size} entiteitstypen en ${ontology.relationTypes.size} relatietypen (met hiërarchie).\n")

        println("Relatietypen (aantal feiten, aandeel):")
        report.relationTypeCounts.entries.sortedByDescending { it.value }.forEach { (type, count) ->
            println("  ${type.padEnd(18)} ${count.toString().padStart(4)}  ${pct(count, report.facts).padStart(4)}  ${ontology.relationTypes.getValue(type).description}")
        }
        val overig = report.relationTypeCounts["OVERIG"] ?: 0
        println("  → ingedeeld: ${report.facts - overig} van ${report.facts} feiten (${pct(report.facts - overig, report.facts)}), nog OVERIG: $overig\n")

        println("Meest voorkomende relatieteksten die nog OVERIG zijn (kandidaten om de ontologie uit te breiden):")
        report.relationTexts.filter { it.typeId == "OVERIG" }.take(25).forEach { println("  ${it.count.toString().padStart(3)}  ${it.phrase}") }

        println("\nEntiteitstypen van de namen (aantal vermeldingen):")
        report.entityTypeCounts.entries.sortedByDescending { it.value }.forEach { (type, count) ->
            val parent = ontology.entityTypes.getValue(type).parentId?.let { " (onder $it)" }.orEmpty()
            println("  ${type.padEnd(14)} ${count.toString().padStart(4)}  ${pct(count, report.entityTypeCounts.values.sum()).padStart(4)}$parent")
        }
        println("  Objecten die een waarde zijn (datum, nummer, beroep, jaar): ${report.valueObjects}\n")

        println("Meest voorkomende namen die nog ONBEKEND zijn:")
        report.entityNames.filter { it.typeId == "ONBEKEND" }.take(20).forEach { println("  ${it.count.toString().padStart(3)}  ${it.name}") }

        println("\nVoorbeelden per type:")
        report.entityNames.groupBy { it.typeId }.toSortedMap().forEach { (type, names) ->
            println("  ${type.padEnd(14)} ${names.take(6).joinToString(" · ") { it.name.take(32) }}")
        }
    }
}

private fun pct(part: Int, total: Int) = if (total == 0) "–" else String.format(DUTCH, "%.0f%%", part * 100.0 / total)
