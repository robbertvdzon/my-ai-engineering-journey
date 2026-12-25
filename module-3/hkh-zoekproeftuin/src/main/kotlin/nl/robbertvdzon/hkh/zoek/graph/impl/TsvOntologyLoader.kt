package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.graph.EntityType
import nl.robbertvdzon.hkh.zoek.graph.GraphSettings
import nl.robbertvdzon.hkh.zoek.graph.KnownLocation
import nl.robbertvdzon.hkh.zoek.graph.ObjectKind
import nl.robbertvdzon.hkh.zoek.graph.Ontology
import nl.robbertvdzon.hkh.zoek.graph.OntologyLoader
import nl.robbertvdzon.hkh.zoek.graph.PatternRule
import nl.robbertvdzon.hkh.zoek.graph.RelationType

// Leest de ontologie uit drie tab-gescheiden bestanden in de resources. Een nieuw type is een nieuwe regel.
class TsvOntologyLoader(private val settings: GraphSettings) : OntologyLoader {

    override fun load(): Ontology {
        val entityRows = rows(settings.entityTypesResource)
        val relationRows = rows(settings.relationTypesResource)
        val entityTypes = entityRows.associate { it[0] to EntityType(it[0], it[1].ifEmpty { null }, it[2]) }
        val entityRules = entityRows.filter { it.size > 3 && it[3].isNotBlank() }.map { PatternRule(it[0], Regex(it[3])) }

        val relationTypes = relationRows.associate {
            it[0] to RelationType(
                id = it[0],
                parentId = it[1].ifEmpty { null },
                description = it[2],
                objectKind = when (it[3]) { "ENTITEIT" -> ObjectKind.ENTITY; "WAARDE" -> ObjectKind.VALUE; else -> error("Onbekende objectsoort ${it[3]} bij relatietype ${it[0]}") },
                domainType = it[4].ifEmpty { null },
                rangeType = it[5].ifEmpty { null },
                functional = it[6] == "ja",
                stateful = it[7] == "ja",
                confirming = it[8] == "ja",
                traversable = it[9] == "ja",
            )
        }
        val relationRules = relationRows.filter { it.size > 10 && it[10].isNotBlank() }.map { PatternRule(it[0], Regex(it[10])) }
        relationTypes.values.forEach { type ->
            listOfNotNull(type.parentId).forEach { require(it in relationTypes) { "Relatietype ${type.id} heeft onbekende ouder $it" } }
            listOfNotNull(type.domainType, type.rangeType).forEach { require(it in entityTypes) { "Relatietype ${type.id} verwijst naar onbekend entiteitstype $it" } }
        }
        entityTypes.values.forEach { type -> type.parentId?.let { require(it in entityTypes) { "Entiteitstype ${type.id} heeft onbekende ouder $it" } } }

        val locations = rows(settings.locationsResource).map { KnownLocation(it[0], it.getOrElse(1) { "" }.split(';').map(String::trim).filter(String::isNotEmpty)) }
        return Ontology(entityTypes, relationTypes, entityRules, relationRules, locations)
    }

    // Regels met de kolommen gesplitst op een tab; kolommen die ontbreken zijn leeg.
    private fun rows(resource: String): List<List<String>> {
        val stream = TsvOntologyLoader::class.java.getResourceAsStream(resource) ?: error("Ontologiebestand $resource niet gevonden")
        return stream.bufferedReader().readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line -> line.split('\t').map(String::trim).let { it + List(12 - it.size.coerceAtMost(12)) { "" } } }
    }
}
