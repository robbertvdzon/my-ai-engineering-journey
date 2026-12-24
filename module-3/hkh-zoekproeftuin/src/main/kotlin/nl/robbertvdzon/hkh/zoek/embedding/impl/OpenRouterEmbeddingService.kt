package nl.robbertvdzon.hkh.zoek.embedding.impl

import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingSettings
import nl.robbertvdzon.hkh.zoek.llm.API_KEY_VARIABLE
import nl.robbertvdzon.hkh.zoek.llm.apiKeyOrNull
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

// Vectoren via OpenRouter (OpenAI-compatibel, POST /embeddings). LET OP: de teksten verlaten de computer.
// Een model heeft zijn eigen vectoren: vectoren van OpenRouter's baai/bge-m3 staan in de database onder die modelnaam,
// los van de lokale bge-m3 (de modelnaam in de tabel verschilt, dus er wordt niets door elkaar gehaald).
class OpenRouterEmbeddingService(private val settings: EmbeddingSettings) : EmbeddingService {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private val json = ObjectMapper()

    override val model: String = "openrouter:${settings.model}"

    override fun embed(texts: List<String>): List<FloatArray> = texts.chunked(settings.batchSize).flatMap { embedBatch(it) }

    private fun embedBatch(texts: List<String>): List<FloatArray> {
        val apiKey = apiKeyOrNull() ?: error("Zet je OpenRouter-sleutel zelf in de omgevingsvariabele $API_KEY_VARIABLE.")
        val body = json.writeValueAsString(mapOf("model" to settings.model, "input" to texts))
        val request = HttpRequest.newBuilder(URI.create("${settings.url.trimEnd('/')}/embeddings"))
            .timeout(Duration.ofMinutes(5))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $apiKey")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "OpenRouter gaf status ${response.statusCode()}: ${response.body().take(300)}" }

        // De volgorde van "data" volgt "index"; sorteer om zeker te zijn.
        val vectors = json.readTree(response.body()).path("data").sortedBy { it.path("index").asInt() }.map { node ->
            val embedding = node.path("embedding")
            FloatArray(embedding.size()) { embedding[it].floatValue() }
        }
        check(vectors.size == texts.size) { "OpenRouter gaf ${vectors.size} vectoren voor ${texts.size} teksten" }
        return vectors
    }
}
