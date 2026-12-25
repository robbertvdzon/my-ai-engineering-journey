package nl.robbertvdzon.hkh.zoek.llm.impl

import nl.robbertvdzon.hkh.zoek.llm.LlmClient
import nl.robbertvdzon.hkh.zoek.llm.LlmLedger
import nl.robbertvdzon.hkh.zoek.llm.LlmResponse

// Eerst in het kasboek kijken (gratis), anders het budget controleren, het model aanroepen en het resultaat bewaren.
// Een bewaard antwoord geeft de oorspronkelijke tijd en kosten terug, zodat rapporten bij herhaling gelijk blijven.
class LedgerLlmClient(private val delegate: LlmClient, private val model: String, private val ledger: LlmLedger) : LlmClient {
    override fun complete(systemPrompt: String, userPrompt: String): LlmResponse {
        ledger.find(model, systemPrompt, userPrompt)?.let { return it }
        ledger.checkBudget()
        return delegate.complete(systemPrompt, userPrompt).also { ledger.record(model, systemPrompt, userPrompt, it) }
    }
}
