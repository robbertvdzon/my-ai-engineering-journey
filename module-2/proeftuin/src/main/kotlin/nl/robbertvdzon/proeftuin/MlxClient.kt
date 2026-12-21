package nl.robbertvdzon.proeftuin

import com.fasterxml.jackson.core.JacksonException
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.time.Duration

/** Herkenbare fouten: elk type vraagt een andere reactie van de aanroeper. */
sealed class ModelFout(melding: String) : Exception(melding) {
    class OngeldigeInhoud(reden: String) : ModelFout("ONGELDIGE_UITVOER: $reden")
    class Timeout(reden: String) : ModelFout("TIMEOUT: $reden")
    class NietBeschikbaar(reden: String) : ModelFout("MODEL_NIET_BESCHIKBAAR: $reden")
}

/**
 * Client voor mlx_lm.server. Zonder [model] gebruikt de server het model en de adapter van het opstartcommando.
 */
class MlxClient(
    private val basis: String = "http://127.0.0.1:8090",
    private val timeout: Duration = Duration.ofSeconds(60),
    private val model: String? = null,
) {
    private val client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build()

    /** De ruwe tekst uit choices[0].message.content. HTTP 200 zegt nog niets over de inhoud. */
    fun chat(systeem: String, gebruiker: String): String {
        val verzoek = buildMap<String, Any> {
            model?.let { put("model", it) }
            put("stream", false)
            put("temperature", 0)
            put("max_tokens", 128)
            put("messages", listOf(mapOf("role" to "system", "content" to systeem), mapOf("role" to "user", "content" to gebruiker)))
        }
        val http = HttpRequest.newBuilder(URI.create("$basis/v1/chat/completions"))
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(verzoek)))
            .build()
        val reactie = try {
            client.send(http, HttpResponse.BodyHandlers.ofString())
        } catch (e: HttpTimeoutException) {
            throw ModelFout.Timeout("geen antwoord binnen ${timeout.toMillis()} ms")
        } catch (e: IOException) {
            throw ModelFout.NietBeschikbaar("geen verbinding met $basis (${e.javaClass.simpleName})")
        }
        if (reactie.statusCode() != 200) {
            throw ModelFout.NietBeschikbaar("HTTP ${reactie.statusCode()} ${reactie.body().take(160)}")
        }
        val keuze = try {
            json.readTree(reactie.body()).path("choices").path(0)
        } catch (e: JacksonException) {
            throw ModelFout.OngeldigeInhoud("antwoord van de server is geen JSON")
        }
        val reden = keuze.path("finish_reason").asText()
        if (reden != "stop") throw ModelFout.OngeldigeInhoud("onvolledig: stopreden '$reden'")
        return keuze.path("message").path("content").asText()
    }

    /** Zelfde contractcontrole als in B3. */
    fun extractie(melding: String): Extractie = try {
        leesExtractie(chat(systeemprompt, melding))
    } catch (e: OngeldigeUitvoer) {
        throw ModelFout.OngeldigeInhoud(e.message.orEmpty())
    }
}
