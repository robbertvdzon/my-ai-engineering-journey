package nl.robbertvdzon.hkh.zoek.rerank.impl

import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.Reranker
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.rerank.RerankSettings
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

// Een cross-encoder (bge-reranker-v2-m3) via llama-server met --reranking, lokaal op deze computer.
// Alle kandidaten gaan in één verzoek naar /v1/rerank; het model beoordeelt vraag + document samen.
// De score is een ruwe logit: alleen de volgorde telt, de waarde is niet begrensd (negatief = niet relevant).
class LlamaServerReranker(private val settings: RerankSettings) : Reranker {
    override val name: String = settings.modelName

    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
    private val mapper = ObjectMapper()

    override fun rerank(vraag: String, results: List<SearchResult>): List<SearchResult> {
        if (results.isEmpty()) return emptyList()
        val body = mapper.writeValueAsString(
            mapOf(
                "query" to vraag,
                "documents" to results.map { it.document.tekst.take(settings.maxCharacters) },
            ),
        )
        val request = HttpRequest.newBuilder(URI.create(settings.url.trimEnd('/') + "/v1/rerank"))
            .header("Content-Type", "application/json")
            .timeout(Duration.ofMinutes(5))
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "Reranker gaf status ${response.statusCode()}: ${response.body().take(200)}" }

        val scored = mapper.readTree(response.body()).path("results").map { node ->
            results[node.path("index").asInt()] to node.path("relevance_score").asDouble()
        }
        check(scored.size == results.size) { "Reranker gaf ${scored.size} scores voor ${results.size} documenten" }
        return scored
            .sortedWith(compareByDescending<Pair<SearchResult, Double>> { it.second }.thenBy { it.first.document.id })
            .map { (result, score) -> result.copy(score = score) }
    }
}
