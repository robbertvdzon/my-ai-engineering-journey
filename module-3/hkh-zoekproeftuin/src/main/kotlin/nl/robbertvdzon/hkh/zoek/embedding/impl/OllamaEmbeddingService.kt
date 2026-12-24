package nl.robbertvdzon.hkh.zoek.embedding.impl

import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingSettings
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

// Haalt vectoren op bij een lokale Ollama (POST /api/embed). Er verlaat geen tekst de computer.
class OllamaEmbeddingService(private val settings: EmbeddingSettings) : EmbeddingService {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private val json = ObjectMapper()

    override val model: String = settings.model

    override fun embed(texts: List<String>): List<FloatArray> =
        texts.chunked(settings.batchSize).flatMap { embedBatch(it) }

    private fun embedBatch(texts: List<String>): List<FloatArray> {
        val body = json.writeValueAsString(mapOf("model" to settings.model, "input" to texts))
        val request = HttpRequest.newBuilder(URI.create("${settings.url.trimEnd('/')}/api/embed"))
            .timeout(Duration.ofMinutes(5))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()

        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "Ollama gaf status ${response.statusCode()}: ${response.body().take(300)}" }

        val vectors = json.readTree(response.body()).path("embeddings").map { vector ->
            FloatArray(vector.size()) { vector[it].floatValue() }
        }
        // Een ontbrekende of verschoven vector zou stilletjes de verkeerde tekst een vector geven.
        check(vectors.size == texts.size) { "Ollama gaf ${vectors.size} vectoren voor ${texts.size} teksten" }
        return vectors
    }
}
