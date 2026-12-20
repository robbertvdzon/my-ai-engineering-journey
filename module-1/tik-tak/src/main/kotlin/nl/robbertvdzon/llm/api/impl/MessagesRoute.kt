package nl.robbertvdzon.llm.api.impl

import com.fasterxml.jackson.databind.JsonNode
import com.sun.net.httpserver.HttpExchange
import nl.robbertvdzon.llm.messages.ChatAnswer
import nl.robbertvdzon.llm.messages.ChatModel
import java.util.UUID

private const val STOP_REASON = "end_turn"
private const val OUTPUT_TOKENS = 1

// Claude Code zet eigen tekst in het user-bericht. Die hoort niet bij wat de gebruiker typte.
private val CLIENT_REMINDER = Regex("<system-reminder>.*?</system-reminder>", RegexOption.DOT_MATCHES_ALL)

// Om geplakte tekst zet Claude Code labels. De labels gaan weg, de tekst ertussen blijft.
private val PASTE_TAG = Regex("</?pasted_content[^>]*>")

// POST /v1/messages: het Messages-protocol van Anthropic, als schil om dezelfde voorspelfunctie.
internal class MessagesRoute(private val models: Map<String, ChatModel>) : Route {

    override fun handle(exchange: HttpExchange) {
        val request = readJson(exchange)
        // Eerst het model: dat bepaalt hoe de tekst verwerkt wordt.
        val model = models.requiredModel(exchange, request)
        val stream = wantsStream(request)

        // Alles wat fout kan gaan gebeurt hier, voordat er iets verstuurd is.
        val answer = model.answer(lastUserText(request))
        println("${model.name} kreeg '${answer.modelInput}' en antwoordt '${answer.text}' (stream $stream)")

        // Vanaf hier verschilt alleen de verpakking.
        if (stream) sendStream(exchange, model, answer) else sendMessage(exchange, model, answer)
    }

    override fun errorBody(status: Int, message: String): Any {
        val type = when (status) {
            404 -> "not_found_error"
            413 -> "request_too_large"
            500 -> "api_error"
            else -> "invalid_request_error"
        }
        return mapOf("type" to "error", "error" to mapOf("type" to type, "message" to message))
    }

    private fun wantsStream(request: JsonNode): Boolean {
        val value = request.get("stream") ?: return false
        if (!value.isBoolean) throw HttpError(400, "Veld 'stream' moet true of false zijn")
        return value.asBoolean()
    }

    // Alleen het laatste user-bericht telt; systeemtekst en eerdere beurten niet.
    private fun lastUserText(request: JsonNode): String {
        val messages = request.get("messages")
        if (messages == null || !messages.isArray) throw HttpError(400, "Veld 'messages' ontbreekt of is geen lijst")

        val message = messages.lastOrNull { it.path("role").asText() == "user" }
            ?: throw HttpError(400, "Er is geen bericht met role 'user'")
        val content = message.path("content")

        val blocks = when {
            content.isTextual -> listOf(content.asText())
            // Alleen tekstblokken; toolresultaten en andere blokken doen niet mee.
            content.isArray -> content
                .filter { it.path("type").asText() == "text" }
                .map { it.path("text").asText() }
            else -> throw HttpError(400, "Veld 'content' moet tekst of een lijst met blokken zijn")
        }

        // Met een regelovergang samenvoegen, zodat de regels van een raster heel blijven.
        return blocks
            .map { it.replace(CLIENT_REMINDER, "").replace(PASTE_TAG, "").trim('\n') }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun sendMessage(exchange: HttpExchange, model: ChatModel, answer: ChatAnswer) {
        val message = message(
            id = newId(),
            model = model,
            content = listOf(textBlock(answer.text)),
            stopReason = STOP_REASON,
            inputTokens = answer.inputTokens,
            outputTokens = OUTPUT_TOKENS,
        )
        sendJson(exchange, 200, message)
    }

    // Server-Sent Events: hetzelfde bericht, in stappen.
    private fun sendStream(exchange: HttpExchange, model: ChatModel, answer: ChatAnswer) {
        exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
        exchange.responseHeaders.add("Cache-Control", "no-cache")
        exchange.sendResponseHeaders(200, 0) // 0: de lengte is vooraf niet bekend

        exchange.responseBody.use { output ->
            fun event(type: String, vararg fields: Pair<String, Any?>) {
                val data = json.writeValueAsString(linkedMapOf<String, Any?>("type" to type) + fields)
                // Een lege regel sluit het event af.
                output.write("event: $type\ndata: $data\n\n".toByteArray())
                output.flush()
            }

            val start = message(newId(), model, emptyList(), null, answer.inputTokens, 0)
            event("message_start", "message" to start)
            event("content_block_start", "index" to 0, "content_block" to textBlock(""))
            event("content_block_delta", "index" to 0, "delta" to mapOf("type" to "text_delta", "text" to answer.text))
            event("content_block_stop", "index" to 0)
            event(
                "message_delta",
                "delta" to mapOf("stop_reason" to STOP_REASON, "stop_sequence" to null),
                "usage" to mapOf("output_tokens" to OUTPUT_TOKENS),
            )
            event("message_stop")
        }
    }

    private fun newId() = "msg_" + UUID.randomUUID().toString().replace("-", "")

    private fun textBlock(text: String) = mapOf("type" to "text", "text" to text)

    private fun message(
        id: String,
        model: ChatModel,
        content: List<Any>,
        stopReason: String?,
        inputTokens: Int,
        outputTokens: Int,
    ): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "type" to "message",
        "role" to "assistant",
        "model" to model.name,
        "content" to content,
        "stop_reason" to stopReason,
        "stop_sequence" to null,
        "usage" to mapOf("input_tokens" to inputTokens, "output_tokens" to outputTokens),
    )
}
