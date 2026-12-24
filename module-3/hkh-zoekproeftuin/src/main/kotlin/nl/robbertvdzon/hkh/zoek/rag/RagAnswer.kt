package nl.robbertvdzon.hkh.zoek.rag

enum class AnswerStatus {
    // De bronnen beantwoorden de vraag.
    ANSWERED,

    // Bronnen spreken elkaar tegen; het antwoord laat beide kanten zien.
    CONFLICTING,

    // De aangeboden bronnen bevatten het antwoord niet.
    INSUFFICIENT_EVIDENCE,
}

// Een bewering met de bron en de letterlijke zin of passage die haar onderbouwt.
data class Claim(
    val text: String,
    val sourceId: String,
    val evidence: String,
)

data class RagAnswer(
    val status: AnswerStatus,
    val answer: String,
    val claims: List<Claim>,
)
