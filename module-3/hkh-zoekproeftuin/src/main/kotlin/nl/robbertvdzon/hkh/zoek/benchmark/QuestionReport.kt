package nl.robbertvdzon.hkh.zoek.benchmark

import nl.robbertvdzon.hkh.zoek.SearchResult

data class QuestionReport(
    val question: ReferenceQuestion,
    val results: List<SearchResult>,
    val searchTimeMs: Double,
) {
    val foundRequired: List<String>
        get() = question.requiredSourceIds.filter { id -> results.any { it.document.id == id } }

    // Gevonden, maar niet nodig voor het antwoord.
    val extraSourceIds: List<String>
        get() = results.map { it.document.id }.filter { it !in question.requiredSourceIds }
}
