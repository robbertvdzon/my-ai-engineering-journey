package nl.robbertvdzon.hkh.zoek.llm.impl

import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.llm.LlmClient
import nl.robbertvdzon.hkh.zoek.llm.LlmResponse
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

private const val NANOS_PER_MS = 1_000_000.0

// Een lokaal taalmodel via Ollama (POST /api/chat). Er verlaat niets de computer; kosten zijn nul (wel rekentijd).
// Redeneermodellen krijgen think=false, zodat de tijd niet in een denkstap verdwijnt en de uitvoer direct JSON is.
class OllamaLlmClient(
    private val url: String,
    private val model: String,
    private val temperature: Double = 0.0,
    private val timeoutSeconds: Long = 600,
    private val jsonMode: Boolean = true,
    private val contextTokens: Int = 8192,
) : LlmClient {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private val mapper = ObjectMapper()

    override fun complete(systemPrompt: String, userPrompt: String): LlmResponse {
        val body = linkedMapOf<String, Any>(
            "model" to model,
            "stream" to false,
            "think" to false,
            "messages" to listOf(
                mapOf("role" to "system", "content" to systemPrompt),
                mapOf("role" to "user", "content" to userPrompt),
            ),
            "options" to mapOf("temperature" to temperature, "num_ctx" to contextTokens),
        )
        if (jsonMode) body["format"] = "json"
        val request = HttpRequest.newBuilder(URI.create(url.trimEnd('/') + "/api/chat"))
            .timeout(Duration.ofSeconds(timeoutSeconds))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
            .build()

        val start = System.nanoTime()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        val elapsedMs = (System.nanoTime() - start) / NANOS_PER_MS
        check(response.statusCode() == 200) { "Ollama gaf status ${response.statusCode()}: ${response.body().take(300)}" }

        val root = mapper.readTree(response.body())
        return LlmResponse(
            text = root.path("message").path("content").asText(""),
            model = root.path("model").asText(model),
            inputTokens = root.path("prompt_eval_count").asInt(0),
            outputTokens = root.path("eval_count").asInt(0),
            durationMs = elapsedMs,
            costUsd = 0.0,
        )
    }
}
