package nl.robbertvdzon.hkh.zoek.analysis

data class TopicSummary(
    val topic: String,
    val summary: String,
)

// Eén bewering uit het artikel. `evidence` staat letterlijk in het artikel. `year` is alleen gevuld als het jaar in het bewijs staat.
// certainty: "certain" (staat zo in de bron), "approximate" (circa, rond, omstreeks) of "uncertain" (vermoedelijk, volgens, waarschijnlijk).
data class ExtractedFact(
    val subject: String,
    val relation: String,
    val objectValue: String,
    val year: Int?,
    val certainty: String,
    val evidence: String,
)

data class DocumentAnalysis(
    val summary: String,
    val topics: List<TopicSummary>,
    val facts: List<ExtractedFact>,
)

// Een feit dat niet door de controle kwam, met de reden. Zulke feiten tellen als verzonnen of ongeldig en worden niet gebruikt.
data class RejectedFact(
    val fact: ExtractedFact,
    val reason: String,
)

// Tijd, tokens en kosten van alle modelaanroepen voor één artikel (bij afzonderlijke aanroepen de som).
data class AnalysisUsage(
    val calls: Int,
    val durationMs: Double,
    val inputTokens: Int,
    val outputTokens: Int,
    // null als een aanroep geen kosten meldde.
    val costUsd: Double?,
)

// Het resultaat voor één artikel. `analysis` is null als de uitvoer niet bruikbaar was (zie errors).
data class AnalysisOutcome(
    val documentId: String,
    val analysis: DocumentAnalysis?,
    val rejectedFacts: List<RejectedFact>,
    val errors: List<String>,
    val usage: AnalysisUsage,
    val rawTexts: List<String>,
    // Hergebruikt uit de opslag in plaats van opnieuw door een model gemaakt.
    val reused: Boolean = false,
) {
    val usable: Boolean get() = analysis != null && errors.isEmpty()
}
