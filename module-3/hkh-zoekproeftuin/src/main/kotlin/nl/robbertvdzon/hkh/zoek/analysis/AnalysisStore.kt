package nl.robbertvdzon.hkh.zoek.analysis

// Wat een analyse uniek maakt: hetzelfde document met een ander model, andere prompt of andere aanpak is een andere analyse.
data class AnalysisKey(
    val documentId: String,
    val provider: String,
    val model: String,
    val promptVersion: String,
    val mode: AnalysisMode,
)

interface AnalysisStore {
    // De opgeslagen analyse, alleen als de contenthash van het artikel nog klopt.
    fun find(key: AnalysisKey, contentHash: String): AnalysisOutcome?

    fun save(key: AnalysisKey, contentHash: String, outcome: AnalysisOutcome)

    // Alle opgeslagen analyses van één model, prompt en aanpak, op document-ID.
    fun loadAll(provider: String, model: String, promptVersion: String, mode: AnalysisMode): Map<String, AnalysisOutcome>
}
