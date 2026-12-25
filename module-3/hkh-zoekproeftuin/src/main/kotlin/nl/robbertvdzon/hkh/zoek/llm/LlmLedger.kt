package nl.robbertvdzon.hkh.zoek.llm

// Het kasboek van betaalde modelaanroepen: bewaart elke aanroep met antwoord en kosten, zodat een herhaalde run niets opnieuw betaalt,
// en bewaakt een maximumbudget voor alle aanroepen samen.
interface LlmLedger {
    // Eerder bewaard antwoord op precies deze combinatie van model en prompts.
    fun find(model: String, systemPrompt: String, userPrompt: String): LlmResponse?
    fun record(model: String, systemPrompt: String, userPrompt: String, response: LlmResponse)
    // Totaal van alle bewaarde kosten in dollars (aanroepen zonder gemelde kosten tellen als 0 en staan in `unpriced`).
    val spentUsd: Double
    val maxUsd: Double
    val unpriced: Int
    // Gooit BudgetExceededException als het budget op is. Wordt vóór elke nieuwe aanroep gecontroleerd.
    fun checkBudget()
}

class BudgetExceededException(message: String) : RuntimeException(message)
