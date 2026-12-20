package nl.robbertvdzon.llm.api.impl

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.sun.net.httpserver.HttpExchange

private const val MAX_BODY_BYTES = 1_000_000

// Een foutmelding met de HTTP-status die erbij hoort.
internal class HttpError(val status: Int, message: String) : Exception(message)

// Een pad van de API.
internal interface Route {
    fun handle(exchange: HttpExchange)

    // De vorm van een foutmelding op dit pad.
    fun errorBody(status: Int, message: String): Any
}

// Streng: tekst achter de JSON is ook een fout.
internal val json: ObjectMapper = ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)

internal fun readJson(exchange: HttpExchange): JsonNode {
    if (exchange.requestMethod != "POST") throw HttpError(405, "Gebruik POST")

    val body = exchange.requestBody.readNBytes(MAX_BODY_BYTES + 1)
    if (body.size > MAX_BODY_BYTES) throw HttpError(413, "Verzoek is te groot")

    return try {
        json.readTree(body)
    } catch (error: JacksonException) {
        throw HttpError(400, "Ongeldige JSON")
    }
}

internal fun JsonNode.requiredText(field: String): String {
    val value = get(field)
    if (value == null || !value.isTextual) throw HttpError(400, "Veld '$field' ontbreekt of is geen tekst")
    return value.asText()
}

// Zoekt het model uit het verzoek op, en onthoudt de naam voor de serverlog.
internal fun <T> Map<String, T>.requiredModel(exchange: HttpExchange, request: JsonNode): T {
    val name = request.requiredText("model")
    exchange.setAttribute(MODEL_ATTRIBUTE, name)
    return this[name] ?: throw HttpError(404, "Model niet beschikbaar: $name")
}

internal const val MODEL_ATTRIBUTE = "model"

internal fun sendJson(exchange: HttpExchange, status: Int, body: Any) {
    val bytes = json.writeValueAsBytes(body)
    exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
    exchange.sendResponseHeaders(status, bytes.size.toLong())
    exchange.responseBody.use { it.write(bytes) }
}
