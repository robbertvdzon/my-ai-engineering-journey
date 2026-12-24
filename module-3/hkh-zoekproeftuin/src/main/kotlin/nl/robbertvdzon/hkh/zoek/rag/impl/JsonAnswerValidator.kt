package nl.robbertvdzon.hkh.zoek.rag.impl

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.rag.AnswerStatus
import nl.robbertvdzon.hkh.zoek.rag.AnswerValidator
import nl.robbertvdzon.hkh.zoek.rag.Claim
import nl.robbertvdzon.hkh.zoek.rag.RagAnswer
import nl.robbertvdzon.hkh.zoek.rag.ValidationResult

// Controles:
//  1. de tekst is geldige JSON in het afgesproken formaat (een omhullende ```json-blok wordt toegestaan);
//  2. elke genoemde bron is daadwerkelijk aangeboden;
//  3. elk bewijsfragment staat letterlijk in die bron (alleen verschillen in witruimte tellen niet);
//  4. ANSWERED heeft onderbouwde beweringen, CONFLICTING minstens twee beweringen uit minstens twee bronnen.
class JsonAnswerValidator : AnswerValidator {
    private val mapper = ObjectMapper()

    override fun validate(modelText: String, offeredSources: List<Document>): ValidationResult {
        val root = try {
            mapper.readTree(stripCodeFence(modelText))
        } catch (e: Exception) {
            return ValidationResult(null, listOf("Geen geldige JSON: ${e.message?.lineSequence()?.firstOrNull()}"))
        }
        if (root == null || !root.isObject) return ValidationResult(null, listOf("De JSON is geen object"))

        val errors = mutableListOf<String>()
        val status = readStatus(root, errors)
        val answerText = root.path("answer").takeIf { it.isTextual }?.asText()?.trim().orEmpty()
        if (answerText.isEmpty()) errors += "Veld 'answer' ontbreekt of is leeg"
        val claims = readClaims(root.path("claims"), errors)
        if (status == null) return ValidationResult(null, errors)

        val answer = RagAnswer(status, answerText, claims)
        val sources = offeredSources.associateBy { it.id }
        claims.forEachIndexed { index, claim ->
            val label = "Bewering ${index + 1}"
            val source = sources[claim.sourceId]
            when {
                source == null -> errors += "$label noemt bron '${claim.sourceId}', die niet is aangeboden"
                claim.evidence.isBlank() -> errors += "$label heeft geen bewijsfragment"
                normalize(claim.evidence) !in normalize(source.tekst) -> errors += "$label: bewijs staat niet letterlijk in ${claim.sourceId}: \"${claim.evidence.take(80)}\""
            }
        }
        if (status == AnswerStatus.ANSWERED && claims.isEmpty()) errors += "Status ANSWERED zonder onderbouwde beweringen"
        if (status == AnswerStatus.CONFLICTING && claims.map { it.sourceId }.distinct().size < 2) {
            errors += "Status CONFLICTING vraagt beweringen uit minstens twee bronnen"
        }
        return ValidationResult(answer, errors)
    }

    private fun readStatus(root: JsonNode, errors: MutableList<String>): AnswerStatus? {
        val text = root.path("status").takeIf { it.isTextual }?.asText()
        val status = AnswerStatus.entries.firstOrNull { it.name == text }
        if (status == null) errors += "Veld 'status' ontbreekt of is onbekend: ${text ?: "(geen)"}"
        return status
    }

    private fun readClaims(node: JsonNode, errors: MutableList<String>): List<Claim> {
        if (node.isMissingNode || node.isNull) return emptyList()
        if (!node.isArray) {
            errors += "Veld 'claims' is geen lijst"
            return emptyList()
        }
        return node.mapIndexedNotNull { index, claim ->
            fun field(name: String) = claim.path(name).takeIf { it.isTextual }?.asText()
            val text = field("text")
            val sourceId = field("sourceId")
            val evidence = field("evidence")
            if (text == null || sourceId == null || evidence == null) {
                errors += "Bewering ${index + 1} mist text, sourceId of evidence"
                null
            } else Claim(text, sourceId, evidence)
        }
    }

    private fun stripCodeFence(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }

    private fun normalize(text: String) = text.replace(Regex("\\s+"), " ").trim()
}
