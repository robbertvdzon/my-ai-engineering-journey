package nl.robbertvdzon.hkh.zoek.graph

import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis

// Hoe vaak een relatietekst uit de analyses voorkomt en in welk type van de ontologie hij valt.
data class PhraseUsage(val phrase: String, val count: Int, val typeId: String)

data class EntityNameUsage(val name: String, val count: Int, val typeId: String)

data class InventoryReport(
    val documents: Int,
    val facts: Int,
    val distinctRelationTexts: Int,
    val relationTypeCounts: Map<String, Int>,
    val relationTexts: List<PhraseUsage>,
    // Namen van onderwerpen en objecten (zonder waarden), per entiteitstype.
    val entityTypeCounts: Map<String, Int>,
    val entityNames: List<EntityNameUsage>,
    val valueObjects: Int,
)

// Stap 1 van R8p: wat staat er in de analyses, en hoeveel daarvan past in de gekozen ontologie?
interface OntologyInventory {
    fun inventory(analyses: Map<String, DocumentAnalysis>): InventoryReport
}
