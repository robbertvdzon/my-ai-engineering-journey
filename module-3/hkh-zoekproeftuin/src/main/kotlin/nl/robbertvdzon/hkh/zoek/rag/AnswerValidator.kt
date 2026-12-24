package nl.robbertvdzon.hkh.zoek.rag

import nl.robbertvdzon.hkh.zoek.Document

// Wat er van de tekst van het model terechtkwam: een geldig antwoord, of de redenen van afkeuring.
// Het antwoord is ook bij afkeuring gevuld als de JSON wel leesbaar was, zodat het te beoordelen is.
data class ValidationResult(
    val answer: RagAnswer?,
    val errors: List<String>,
) {
    val accepted: Boolean get() = answer != null && errors.isEmpty()
}

// Controleert de JSON van het model tegen de bronnen die we hebben aangeboden. Het model wordt nooit vertrouwd.
interface AnswerValidator {
    fun validate(modelText: String, offeredSources: List<Document>): ValidationResult
}
