package nl.robbertvdzon.hkh.zoek.graph

// De gegevens van de knowledge graph. Alle id's zijn tekst, zodat een andere opslag ze kan overnemen.

enum class ReviewStatus {
    // Zeker genoeg: een bekende locatie, een naam binnen één bron of een koppeling met bevestigend bewijs.
    CONFIRMED,

    // Er is een open kandidaatkoppeling met een andere entiteit; een mens moet beoordelen of het dezelfde is.
    NEEDS_REVIEW,
}

data class Entity(
    val id: String,
    val typeId: String,
    val name: String,
    val reviewStatus: ReviewStatus,
    // In hoeveel bronnen de entiteit voorkomt.
    val documentCount: Int,
    // Waarom bronnen in deze entiteit zijn samengevoegd; null als dat niet is gebeurd.
    val note: String? = null,
)

// Een andere naam voor een entiteit, met de bron waar die naam stond.
data class EntityAlias(
    val entityId: String,
    val alias: String,
    val documentId: String?,
    // Hoe de naam bij de entiteit kwam, bijvoorbeeld "bijnaam tussen haakjes" of "korte vorm in dezelfde bron".
    val method: String,
)

// Een relatie tussen twee entiteiten, of van een entiteit naar een waarde (datum, nummer, beroep).
// `year`, `validFrom` en `validUntil` zijn jaartallen; een onbekend jaartal is null, nooit 0.
data class Relation(
    val id: String,
    val subjectId: String,
    val typeId: String,
    val objectEntityId: String?,
    val objectValue: String?,
    // De formulering uit de bron, ook als het type OVERIG is.
    val relationText: String,
    val year: Int?,
    val validFrom: Int?,
    val validUntil: Int?,
    // De beste zekerheid van alle bewijsstukken: certain, approximate of uncertain.
    val certainty: String,
    val evidenceCount: Int,
)

data class Evidence(
    val id: String,
    val relationId: String,
    val documentId: String,
    // Letterlijk uit het artikel.
    val evidence: String,
    val certainty: String,
    val year: Int?,
)

enum class MentionRole { SUBJECT, OBJECT }

enum class MentionResolution {
    // Samengevoegd met een entiteit uit een andere bron op grond van een naam en bevestigend bewijs, of een bekende locatie.
    MERGED,

    // Binnen dezelfde bron gekoppeld (volledige naam en korte vorm).
    SAME_DOCUMENT,

    // Een eigen entiteit; er is geen koppeling met andere bronnen vastgesteld.
    NEW,

    // Een eigen entiteit, maar er is een kandidaatkoppeling die nog beoordeeld moet worden.
    NEEDS_REVIEW,
}

// Een naam zoals die in een bron staat, en bij welke entiteit hij is ingedeeld.
data class Mention(
    val id: String,
    val documentId: String,
    val role: MentionRole,
    val rawName: String,
    val entityId: String,
    val resolution: MentionResolution,
)

enum class CandidateStatus { OPEN, ACCEPTED, REJECTED }

// Twee entiteiten die mogelijk dezelfde zijn, met de reden en een score tussen 0 en 1.
data class CandidateLink(
    val entityAId: String,
    val entityBId: String,
    val score: Double,
    // Bijvoorbeeld "zelfde naam" of "fuzzy naam".
    val method: String,
    val reason: String,
    val status: CandidateStatus,
)

// Een zoekresultaat op een naam: de entiteit en hoe sterk de naam of een alias overeenkomt (1,0 is exact).
data class EntityMatch(
    val entity: Entity,
    val score: Double,
    val matchedName: String,
)

// Eén van de tegenstrijdige beweringen over hetzelfde onderwerp.
data class Claim(
    val relationId: String,
    val value: String,
    val documentIds: List<String>,
    val evidence: List<String>,
)

// Een functionele relatie (zoals het bouwjaar) met meer dan één verschillende waarde.
data class Contradiction(
    val subject: Entity,
    val relationTypeId: String,
    val claims: List<Claim>,
)

// Een entiteit die via een pad van relaties bij het startpunt hoort.
data class Connection(
    val entity: Entity,
    // Het aantal relaties vanaf het startpunt.
    val distance: Int,
)
