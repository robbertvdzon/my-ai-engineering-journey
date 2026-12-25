package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.graph.EntityNameUsage
import nl.robbertvdzon.hkh.zoek.graph.InventoryReport
import nl.robbertvdzon.hkh.zoek.graph.ObjectKind
import nl.robbertvdzon.hkh.zoek.graph.Ontology
import nl.robbertvdzon.hkh.zoek.graph.OntologyInventory
import nl.robbertvdzon.hkh.zoek.graph.PhraseUsage

class RuleBasedOntologyInventory(
    private val ontology: Ontology,
    private val normalizer: NameNormalizer,
    private val typer: EntityTyper,
) : OntologyInventory {

    override fun inventory(analyses: Map<String, DocumentAnalysis>): InventoryReport {
        val facts = analyses.values.flatMap { it.facts }.filter { it.objectValue.isNotBlank() && it.subject.isNotBlank() }
        val phrases = facts.groupingBy { it.relation.trim().lowercase() }.eachCount()
        val phraseTypes = phrases.mapValues { (phrase, _) -> (ontology.relationRules.firstOrNull { it.pattern.containsMatchIn(phrase) }?.typeId ?: "OVERIG") }
        val usages = phrases.map { (phrase, count) -> PhraseUsage(phrase, count, phraseTypes.getValue(phrase)) }.sortedWith(compareByDescending<PhraseUsage> { it.count }.thenBy { it.phrase })
        val typeCounts = facts.groupingBy { phraseTypes.getValue(it.relation.trim().lowercase()) }.eachCount().toSortedMap()

        var valueObjects = 0
        val names = mutableMapOf<Pair<String, String>, Int>()
        facts.forEach { fact ->
            val relationType = ontology.relationTypes.getValue(phraseTypes.getValue(fact.relation.trim().lowercase()))
            if (!ValueShape.isValue(fact.subject)) {
                val clean = normalizer.clean(fact.subject)
                names.merge(clean.display to typer.type(clean, relationType.domainType).typeId, 1, Int::plus)
            }
            if (relationType.objectKind == ObjectKind.VALUE || ValueShape.isValue(fact.objectValue)) {
                valueObjects++
            } else {
                val clean = normalizer.clean(fact.objectValue)
                names.merge(clean.display to typer.type(clean, relationType.rangeType).typeId, 1, Int::plus)
            }
        }
        val entityNames = names.map { (key, count) -> EntityNameUsage(key.first, count, key.second) }.sortedWith(compareByDescending<EntityNameUsage> { it.count }.thenBy { it.name })
        return InventoryReport(
            documents = analyses.size, facts = facts.size, distinctRelationTexts = phrases.size, relationTypeCounts = typeCounts,
            relationTexts = usages, entityTypeCounts = entityNames.groupBy { it.typeId }.mapValues { (_, list) -> list.sumOf { it.count } }.toSortedMap(),
            entityNames = entityNames, valueObjects = valueObjects,
        )
    }
}
