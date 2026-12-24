package nl.robbertvdzon.hkh.zoek.llm.impl

import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.llm.API_KEY_VARIABLE
import nl.robbertvdzon.hkh.zoek.llm.apiKeyOrNull
import nl.robbertvdzon.hkh.zoek.llm.LlmClient
import nl.robbertvdzon.hkh.zoek.llm.LlmResponse
import nl.robbertvdzon.hkh.zoek.llm.LlmSettings
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

private const val NANOS_PER_MS = 1_000_000.0

// OpenRouter (OpenAI-compatibel, POST /chat/completions). LET OP: de prompts, dus ook de brontekst, verlaten
// de computer en gaan naar OpenRouter en het gekozen model. De sleutel komt alleen uit een omgevingsvariabele.
class OpenRouterLlmClient(private val settings: LlmSettings) : LlmClient {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private val mapper = ObjectMapper()

    override fun complete(systemPrompt: String, userPrompt: String): LlmResponse {
        val apiKey = apiKeyOrNull()
            ?: error("Zet je OpenRouter-sleutel zelf in de omgevingsvariabele $API_KEY_VARIABLE (die lees ik nergens anders uit).")

        val body = linkedMapOf<String, Any>(
            "model" to settings.model,
            "temperature" to settings.temperature,
            "max_tokens" to settings.maxTokens,
            "messages" to listOf(
                mapOf("role" to "system", "content" to systemPrompt),
                mapOf("role" to "user", "content" to userPrompt),
            ),
            // Laat OpenRouter de kosten van deze aanroep meesturen.
            "usage" to mapOf("include" to true),
        )
        if (settings.jsonMode) body["response_format"] = mapOf("type" to "json_object")

        val request = HttpRequest.newBuilder(URI.create(settings.url.trimEnd('/') + "/chat/completions"))
            .timeout(Duration.ofSeconds(settings.timeoutSeconds))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $apiKey")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
            .build()

        val start = System.nanoTime()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        val elapsedMs = (System.nanoTime() - start) / NANOS_PER_MS
        check(response.statusCode() == 200) { "OpenRouter gaf status ${response.statusCode()}: ${response.body().take(300)}" }

        val root = mapper.readTree(response.body())
        val text = root.path("choices").path(0).path("message").path("content").asText("")
        check(text.isNotBlank()) { "OpenRouter gaf een leeg antwoord: ${response.body().take(300)}" }
        val usage = root.path("usage")
        return LlmResponse(
            text = text,
            model = root.path("model").asText(settings.model),
            inputTokens = usage.path("prompt_tokens").asInt(0),
            outputTokens = usage.path("completion_tokens").asInt(0),
            durationMs = elapsedMs,
            costUsd = usage.path("cost").takeIf { it.isNumber }?.asDouble(),
        )
    }
}
