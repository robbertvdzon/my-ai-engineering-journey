package nl.robbertvdzon.llm.dashboard

enum class Status(val text: String) {
    READY("klaar om te starten"),
    RUNNING("training loopt"),
    PAUSED("gepauzeerd"),
    DONE("training klaar"),
}

// Loss en aantal juiste voorspellingen na een aantal epochs.
data class Measurement(
    val epoch: Int,
    val trainingLoss: Double,
    val trainingCorrect: Int,
    val trainingTotal: Int,
    val validationLoss: Double,
    val validationCorrect: Int,
    val validationTotal: Int,
)

// Alles wat het dashboard van de huidige run laat zien.
data class SessionState(
    val status: Status,
    val epoch: Int,
    val settings: RunSettings,
    val measurements: List<Measurement>,
)
