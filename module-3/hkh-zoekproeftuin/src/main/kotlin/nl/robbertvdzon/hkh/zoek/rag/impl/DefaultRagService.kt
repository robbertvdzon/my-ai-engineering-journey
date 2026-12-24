package nl.robbertvdzon.hkh.zoek.rag.impl

import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.llm.LlmClient
import nl.robbertvdzon.hkh.zoek.rag.AnswerValidator
import nl.robbertvdzon.hkh.zoek.rag.RagResult
import nl.robbertvdzon.hkh.zoek.rag.RagService
import nl.robbertvdzon.hkh.zoek.rag.RagSettings

private const val NANOS_PER_MS = 1_000_000.0

class DefaultRagService(
    private val searchEngine: SearchEngine,
    private val llmClient: LlmClient,
    private val validator: AnswerValidator,
    private val settings: RagSettings,
) : RagService {

    override fun answer(query: SearchQuery): RagResult {
        val start = System.nanoTime()
        val sources = searchEngine.search(query).take(settings.sourceCount)
        val searchMs = (System.nanoTime() - start) / NANOS_PER_MS

        // Ook zonder bronnen vragen we het model: het hoort dan INSUFFICIENT_EVIDENCE te antwoorden.
        val response = llmClient.complete(
            RagPromptBuilder.systemPrompt,
            RagPromptBuilder.userPrompt(query.vraag, sources, settings.maxCharactersPerSource),
        )
        // De controle gebruikt de bronnen zoals het model ze kreeg, dus ook met dezelfde afkapping.
        val offered = sources.map { it.document.copy(tekst = it.document.tekst.take(settings.maxCharactersPerSource)) }
        return RagResult(query, sources, searchMs, response, validator.validate(response.text, offered))
    }
}
