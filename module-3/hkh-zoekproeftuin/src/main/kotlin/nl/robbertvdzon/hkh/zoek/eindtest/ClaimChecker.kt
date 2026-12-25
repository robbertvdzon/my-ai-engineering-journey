package nl.robbertvdzon.hkh.zoek.eindtest

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.llm.LlmResponse

enum class ClaimVerdict { SUPPORTED, CONTRADICTED, NOT_FOUND, UNREADABLE }

// Het oordeel van de controleur over één bewering, met een voorgestelde correctie als de bewering niet klopt.
data class ClaimCheck(val verdict: ClaimVerdict, val correction: String?, val usage: LlmResponse?)

// Controleert een bewering tegen de bronnen waarop ze zich beroept.
interface ClaimChecker {
    fun check(claim: String, sources: List<Document>): ClaimCheck
}

// Een bewering voor de test van de controleur. `original` is de juiste versie; bij een foute bewering is `mutatedFrom` het stuk dat we vervingen.
data class TestClaim(
    val text: String,
    val questionId: Int,
    val sourceIds: List<String>,
    val isCorrect: Boolean,
    // De waarden (jaartallen, getallen, namen) die in de juiste bewering staan en in een goede correctie moeten terugkomen.
    val keyValues: List<String>,
    val mutation: String,
)
