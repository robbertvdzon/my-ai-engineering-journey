package nl.robbertvdzon.hkh.zoek.graph

// Een naam zoals die in een feit staat, met wat er al over bekend is.
data class MentionRecord(
    val id: Int,
    val documentId: String,
    val role: MentionRole,
    val rawName: String,
    // De naam na het opschonen (zonder lidwoord en aanhalingstekens).
    val displayName: String,
    // De naam voor vergelijken: kleine letters, zonder leestekens en accenten.
    val key: String,
    val typeId: String,
    // Een eigennaam is voldoende uniek om bronnen op naam te koppelen. "De foto" of "noodkapel" is dat niet.
    val properName: Boolean,
    // Andere schrijfwijzen die al in de naam zaten, zoals een bijnaam tussen haakjes.
    val extraAliases: List<String>,
)

// Een feit met verwijzingen naar zijn namen. Het object is een vermelding of een waarde.
data class FactRecord(
    val documentId: String,
    val factIndex: Int,
    val relationType: RelationType,
    val relationText: String,
    val subjectMention: Int,
    val objectMention: Int?,
    val objectValue: String?,
    val year: Int?,
    val certainty: String,
    val evidence: String,
)

data class EntityDraft(
    val index: Int,
    val typeId: String,
    val name: String,
    val aliases: List<EntityAlias>,
    val documentIds: Set<String>,
    val reviewStatus: ReviewStatus,
    // Waarom bronnen zijn samengevoegd; null als er niets is samengevoegd.
    val note: String?,
)

data class CandidateDraft(
    val entityA: Int,
    val entityB: Int,
    val score: Double,
    val method: String,
    val reason: String,
    val status: CandidateStatus,
)

data class ResolutionResult(
    val entities: List<EntityDraft>,
    // Vermelding-id naar index in `entities`.
    val entityOfMention: Map<Int, Int>,
    val resolutionOfMention: Map<Int, MentionResolution>,
    val candidates: List<CandidateDraft>,
)

// Beslist welke vermeldingen dezelfde entiteit zijn. Zekere koppelingen worden gemaakt; twijfel blijft als kandidaat bewaard.
interface EntityResolver {
    fun resolve(mentions: List<MentionRecord>, facts: List<FactRecord>): ResolutionResult
}
