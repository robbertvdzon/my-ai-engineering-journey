package nl.robbertvdzon.hkh.zoek.graph

import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis

// Alles wat een bouwrun oplevert, nog in het geheugen. De opslag (GraphStore) schrijft het naar de database.
data class GraphContent(
    val entities: List<Entity>,
    val aliases: List<EntityAlias>,
    val relations: List<Relation>,
    val evidence: List<Evidence>,
    val mentions: List<Mention>,
    val candidateLinks: List<CandidateLink>,
    val report: GraphBuildReport,
)

// Wat er bij het bouwen gebeurde, voor controle en de kostenraming.
data class GraphBuildReport(
    val documents: Int,
    val facts: Int,
    // Feiten waarvan het onderwerp een jaartal, datum of nummer was: daar is geen entiteit van te maken.
    val skippedFacts: Int,
    // Feiten waarvan het object een waarde bleek terwijl het type een entiteit verwachtte.
    val objectsCoercedToValue: Int,
    val relationsByType: Map<String, Int>,
    val entitiesByType: Map<String, Int>,
    val milliseconds: Long,
)

// Bouwt de graph uit de analyses van R7 (document-ID naar analyse). Geen modelaanroepen.
interface GraphBuilder {
    fun build(analyses: Map<String, DocumentAnalysis>): GraphContent
}

interface GraphStore {
    // Vervangt de hele graph (de ontologie en de inhoud). Een bouwrun is deterministisch, dus opnieuw bouwen geeft dezelfde id's.
    fun replace(ontology: Ontology, content: GraphContent)

    // Voegt kandidaatkoppelingen toe voor entiteiten met sterk gelijkende namen (pg_trgm) die niet in dezelfde bron staan.
    // Geeft het aantal nieuwe kandidaten.
    // Alleen voor de opgegeven entiteitstypen en alleen namen zonder cijfers (Rijksstraatweg 45 en 51 zijn twee adressen).
    fun addFuzzyCandidates(threshold: Double, typeIds: Set<String>): Int
}
