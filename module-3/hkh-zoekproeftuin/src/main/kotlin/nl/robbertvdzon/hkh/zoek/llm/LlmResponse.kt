package nl.robbertvdzon.hkh.zoek.llm

// Het antwoord van een taalmodel met de gegevens om snelheid en kosten te vergelijken.
data class LlmResponse(
    val text: String,
    // Het model dat daadwerkelijk antwoordde (OpenRouter kan een alias omzetten).
    val model: String,
    val inputTokens: Int,
    val outputTokens: Int,
    val durationMs: Double,
    // In dollars, als de aanbieder het meldt. Anders null: nooit zelf raden.
    val costUsd: Double?,
)
