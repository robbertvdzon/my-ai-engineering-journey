package nl.robbertvdzon.hkh.zoek.graph

// Vragen aan de knowledge graph. Alle antwoorden komen uit de database; er is geen model bij betrokken.
interface KnowledgeGraphService {
    // Entiteiten met deze naam of een alias, het best passende eerst. Een naam van één woord (een achternaam) vindt ook
    // volledige namen waarin dat woord voorkomt. Alleen matches vanaf minimumScore (1,0 is exact).
    fun findEntities(name: String, minimumScore: Double = 0.5): List<Entity>

    // Hetzelfde met de score en de naam waarop de entiteit gevonden is.
    fun findEntityMatches(name: String, minimumScore: Double): List<EntityMatch>

    fun getEntity(entityId: String): Entity?

    fun findAliases(entityId: String): List<EntityAlias>

    // Alle relaties waarin de entiteit onderwerp of object is.
    fun findRelations(entityId: String): List<Relation>

    // De bronnen met het letterlijke bewijs bij één relatie.
    fun findEvidence(relationId: String): List<Evidence>

    // Entiteiten binnen `depth` relaties van de startentiteit (zonder die entiteit zelf). Alleen relaties met "volgen"
    // worden gevolgd, en een entiteit met meer relaties dan het hubmaximum wordt niet verder uitgebreid.
    fun findRelatedEntities(entityId: String, depth: Int): List<Entity>

    // Hetzelfde met de afstand per entiteit.
    fun findConnections(entityId: String, depth: Int): List<Connection>

    // Het kortste pad van relaties tussen twee entiteiten, of een lege lijst.
    fun findPath(fromEntityId: String, toEntityId: String, maxDepth: Int): List<Relation>

    // De bronnen waarin de entiteit voorkomt.
    fun findDocuments(entityId: String): List<String>

    // Mogelijke koppelingen met andere entiteiten die nog beoordeeld moeten worden.
    fun findCandidateLinks(entityId: String): List<CandidateLink>

    // Functionele relaties met verschillende waarden, bijvoorbeeld twee bouwjaren voor hetzelfde pand.
    fun findContradictions(): List<Contradiction>
}
