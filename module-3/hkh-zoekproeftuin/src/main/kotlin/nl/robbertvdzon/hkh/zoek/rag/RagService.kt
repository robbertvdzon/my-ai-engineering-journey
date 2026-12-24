package nl.robbertvdzon.hkh.zoek.rag

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.llm.LlmResponse

// Het volledige resultaat van één vraag, ook als het antwoord is afgekeurd.
data class RagResult(
    val query: SearchQuery,
    // De bronnen die aan het model zijn aangeboden, in volgorde van de zoekactie.
    val sources: List<SearchResult>,
    val searchMs: Double,
    val llm: LlmResponse,
    val validation: ValidationResult,
) {
    val accepted: Boolean get() = validation.accepted
}

// Vraag -> zoeken -> de beste bronnen -> prompt met de originele bronteksten -> gestructureerd antwoord -> controle.
interface RagService {
    fun answer(query: SearchQuery): RagResult
}
