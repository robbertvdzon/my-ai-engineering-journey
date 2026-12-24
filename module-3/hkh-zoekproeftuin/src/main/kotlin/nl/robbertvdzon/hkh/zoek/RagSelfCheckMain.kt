package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.cli.impl.TextRagResultFormatter
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.llm.LlmClient
import nl.robbertvdzon.hkh.zoek.llm.LlmResponse
import nl.robbertvdzon.hkh.zoek.rag.AnswerStatus
import nl.robbertvdzon.hkh.zoek.rag.RagSettings
import nl.robbertvdzon.hkh.zoek.rag.impl.DefaultRagService
import nl.robbertvdzon.hkh.zoek.rag.impl.JsonAnswerValidator
import nl.robbertvdzon.hkh.zoek.testdata.fictionalDocuments

// Controleert de validatie van RAG-antwoorden zonder netwerk en zonder database: een nep-taalmodel geeft vaste antwoorden
// op de fictieve bronnen F1–F4. Elk geval hoort goedgekeurd of afgekeurd te worden om de genoemde reden.
fun main() {
    val query = SearchQuery("Welke zaak bezocht J. Veld?", listOf("veld", "bakkerij"))
    val good = """{"status":"ANSWERED","answer":"J. Veld bezocht bakkerij De Molen.","claims":[{"text":"Veld bezocht De Molen","sourceId":"F1","evidence":"bezocht J. Veld de bakkerij De Molen"}]}"""

    val cases: List<Triple<String, String, String?>> = listOf(
        Triple("geldig antwoord", good, null),
        Triple("geldig in codeblok", "```json\n$good\n```", null),
        Triple("bewijs met andere witruimte", good.replace("bezocht J. Veld de", "bezocht  J. Veld\\nde"), null),
        Triple("geen JSON", "Veld bezocht De Molen.", "Geen geldige JSON"),
        Triple("onbekende status", good.replace("ANSWERED", "MISSCHIEN"), "'status'"),
        Triple("verzonnen bron", good.replace("\"F1\"", "\"F9\""), "niet is aangeboden"),
        Triple("bewijs niet letterlijk", good.replace("bezocht J. Veld de bakkerij", "ging naar de bakkerij"), "niet letterlijk"),
        Triple("bewijs uit andere bron", good.replace("\"F1\"", "\"F2\""), "niet letterlijk"),
        Triple("ANSWERED zonder claims", """{"status":"ANSWERED","answer":"Een bakkerij.","claims":[]}""", "zonder onderbouwde"),
        Triple("CONFLICTING met één bron", good.replace("ANSWERED", "CONFLICTING"), "minstens twee bronnen"),
        Triple("geen bewering zonder bewijs", good.replace("bezocht J. Veld de bakkerij De Molen", ""), "geen bewijsfragment"),
        Triple("onvoldoende bewijs zonder claims", """{"status":"INSUFFICIENT_EVIDENCE","answer":"De omzet staat niet in de bronnen.","claims":[]}""", null),
    )

    var failures = 0
    cases.forEach { (name, modelText, expectedError) ->
        val service = DefaultRagService(
            KeywordSearchEngine(fictionalDocuments),
            FixedLlm(modelText),
            JsonAnswerValidator(),
            RagSettings("B", 10, 6000),
        )
        val result = service.answer(query)
        val ok = if (expectedError == null) result.accepted else !result.accepted && result.validation.errors.any { expectedError in it }
        if (!ok) failures++
        println("${if (ok) "OK      " else "FOUT    "} $name -> ${if (result.accepted) "goedgekeurd" else "afgekeurd: ${result.validation.errors.joinToString(" | ")}"}")
    }
    check(failures == 0) { "$failures geval(len) gaf een ander oordeel dan verwacht" }

    val shown = DefaultRagService(KeywordSearchEngine(fictionalDocuments), FixedLlm(good), JsonAnswerValidator(), RagSettings("B", 10, 6000)).answer(query)
    check(shown.validation.answer?.status == AnswerStatus.ANSWERED)
    println("\nVoorbeeld van de CLI-weergave (nep-model):\n\n" + TextRagResultFormatter().format(shown))
}

private class FixedLlm(private val text: String) : LlmClient {
    override fun complete(systemPrompt: String, userPrompt: String) =
        LlmResponse(text, "nep-model", inputTokens = userPrompt.length / 4, outputTokens = text.length / 4, durationMs = 1.0, costUsd = null)
}
