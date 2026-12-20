package nl.robbertvdzon.proeftuin

import java.io.UncheckedIOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlin.streams.asSequence

data class Instellingen(
    val schema: Boolean = true,
    val stream: Boolean = false,
    val temperature: Double = 0.0,
    val topK: Int? = null,
    val topP: Double? = null,
    val seed: Int? = null,
    val numPredict: Int = 128,
)

data class Antwoord(
    val inhoud: String,
    val klaar: Boolean,
    val stopreden: String?,
    val fragmenten: Int,
    val meetvelden: Meetvelden = Meetvelden(),
)

/** Tellers en tijden uit het slotbericht van Ollama; duren in nanoseconden. */
data class Meetvelden(
    val laadNs: Long = 0,
    val promptTokens: Int = 0,
    val promptUitCache: Int = 0,
    val uitvoerTokens: Int = 0,
    val generatieNs: Long = 0,
) {
    val tokensPerSeconde get() = if (generatieNs == 0L) 0.0 else uitvoerTokens * 1e9 / generatieNs
}

/**
 * Voegt de protocolberichten samen. Bij stream=false is dat er precies een.
 * Alleen done=true met stopreden "stop" levert een bruikbaar antwoord op.
 */
fun voegSamen(regels: Sequence<String>): Antwoord {
    val inhoud = StringBuilder()
    var klaar = false
    var stopreden: String? = null
    var fragmenten = 0
    var meetvelden = Meetvelden()
    for (regel in regels.filter { it.isNotBlank() }) {
        val bericht = json.readTree(regel)
        bericht["error"]?.let { throw OngeldigeUitvoer("fout van Ollama: ${it.asText()}") }
        val deel = bericht.path("message").path("content").asText("")
        if (deel.isNotEmpty()) fragmenten++
        inhoud.append(deel)
        if (bericht.path("done").asBoolean(false)) {
            klaar = true
            stopreden = bericht.path("done_reason").asText(null)
            meetvelden = Meetvelden(
                bericht.path("load_duration").asLong(),
                bericht.path("prompt_eval_count").asInt(),
                bericht.path("prompt_eval_cached_count").asInt(),
                bericht.path("eval_count").asInt(),
                bericht.path("eval_duration").asLong(),
            )
        }
    }
    return Antwoord(inhoud.toString(), klaar, stopreden, fragmenten, meetvelden)
}

fun valideer(antwoord: Antwoord): Extractie {
    if (!antwoord.klaar) throw OngeldigeUitvoer("onvolledig: stream afgebroken voor done=true")
    if (antwoord.stopreden != "stop") throw OngeldigeUitvoer("onvolledig: stopreden '${antwoord.stopreden}'")
    return leesExtractie(antwoord.inhoud)
}

class Ollama(val model: String = "qwen3.5:9b", private val basis: String = "http://127.0.0.1:11434") {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()

    /** Haalt het model uit het geheugen, zodat er steeds maar een variant geladen is. */
    fun ontlaad() {
        val http = HttpRequest.newBuilder(URI.create("$basis/api/generate"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(mapOf("model" to model, "keep_alive" to 0))))
            .build()
        client.send(http, HttpResponse.BodyHandlers.discarding())
    }

    /** [bijRegel] krijgt elke ontvangen regel direct, zodat de aanroeper de aankomsttijd kan meten. */
    fun chat(
        systeem: String,
        melding: String,
        inst: Instellingen,
        schema: Any = antwoordSchema,
        bijRegel: (String) -> Unit = {},
    ): Antwoord {
        val opties = buildMap<String, Any> {
            put("temperature", inst.temperature)
            put("num_ctx", 4096)
            put("num_predict", inst.numPredict)
            inst.topK?.let { put("top_k", it) }
            inst.topP?.let { put("top_p", it) }
            inst.seed?.let { put("seed", it) }
        }
        val verzoek = buildMap<String, Any> {
            put("model", model)
            put("stream", inst.stream)
            put("think", false)
            put("options", opties)
            put("messages", listOf(mapOf("role" to "system", "content" to systeem), mapOf("role" to "user", "content" to melding)))
            if (inst.schema) put("format", schema)
        }
        val http = HttpRequest.newBuilder(URI.create("$basis/api/chat"))
            .timeout(Duration.ofMinutes(2))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(verzoek)))
            .build()
        val reactie = client.send(http, HttpResponse.BodyHandlers.ofLines())
        return reactie.body().use { regels ->
            if (reactie.statusCode() != 200) {
                throw OngeldigeUitvoer("HTTP ${reactie.statusCode()}: ${regels.asSequence().joinToString(" ")}")
            }
            try {
                voegSamen(regels.asSequence().onEach(bijRegel))
            } catch (e: UncheckedIOException) {
                // De HTTP-client meldt een weggevallen verbinding tijdens het lezen van de regels zo.
                throw OngeldigeUitvoer("onvolledig: verbinding verbroken tijdens het lezen (${e.cause?.message})")
            }
        }
    }
}
