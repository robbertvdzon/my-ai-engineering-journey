package nl.robbertvdzon.hkh.zoek.llm.impl

import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.llm.BudgetExceededException
import nl.robbertvdzon.hkh.zoek.llm.LlmLedger
import nl.robbertvdzon.hkh.zoek.llm.LlmResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest

// Eén regel JSON per aanroep. De sleutel is een hash van model en prompts, dus een andere prompt of een ander model is een nieuwe aanroep.
class FileLlmLedger(private val file: Path, override val maxUsd: Double) : LlmLedger {
    private val mapper = ObjectMapper()
    private val entries = HashMap<String, LlmResponse>()
    private var spent = 0.0
    private var missingCost = 0

    init {
        if (Files.exists(file)) Files.readAllLines(file).filter { it.isNotBlank() }.forEach { line ->
            val node = mapper.readTree(line)
            entries[node.path("key").asText()] = LlmResponse(
                text = node.path("text").asText(), model = node.path("model").asText(), inputTokens = node.path("inputTokens").asInt(),
                outputTokens = node.path("outputTokens").asInt(), durationMs = node.path("durationMs").asDouble(),
                costUsd = node.path("costUsd").takeIf { it.isNumber }?.asDouble(),
            )
            val cost = node.path("costUsd").takeIf { it.isNumber }?.asDouble()
            if (cost == null) missingCost++ else spent += cost
        }
    }

    override val spentUsd: Double @Synchronized get() = spent
    override val unpriced: Int @Synchronized get() = missingCost

    @Synchronized override fun find(model: String, systemPrompt: String, userPrompt: String) = entries[key(model, systemPrompt, userPrompt)]

    @Synchronized override fun record(model: String, systemPrompt: String, userPrompt: String, response: LlmResponse) {
        val key = key(model, systemPrompt, userPrompt)
        entries[key] = response
        response.costUsd?.let { spent += it } ?: run { missingCost++ }
        val line = mapper.writeValueAsString(
            linkedMapOf(
                "key" to key, "requested" to model, "model" to response.model, "text" to response.text, "inputTokens" to response.inputTokens,
                "outputTokens" to response.outputTokens, "durationMs" to response.durationMs, "costUsd" to response.costUsd,
            ),
        )
        Files.writeString(file, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND)
    }

    @Synchronized override fun checkBudget() {
        if (spent >= maxUsd) throw BudgetExceededException("Budget van $${"%.2f".format(maxUsd)} is op (besteed $${"%.2f".format(spent)}); geen nieuwe aanroepen.")
    }

    private fun key(model: String, system: String, user: String): String =
        MessageDigest.getInstance("SHA-256").digest("$model\u0000$system\u0000$user".toByteArray()).joinToString("") { "%02x".format(it) }
}
