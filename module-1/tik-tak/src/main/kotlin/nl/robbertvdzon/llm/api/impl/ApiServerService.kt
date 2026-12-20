package nl.robbertvdzon.llm.api.impl

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import nl.robbertvdzon.llm.api.ApiServer
import nl.robbertvdzon.llm.inference.InvalidInputException
import nl.robbertvdzon.llm.inference.Predictor
import nl.robbertvdzon.llm.messages.ChatModel
import java.net.InetAddress
import java.net.InetSocketAddress

// Koppelt de paden aan de routes en maakt van fouten een nette reactie.
class ApiServerService(
    predictors: Map<String, Predictor>, // voor /predict
    chatModels: List<ChatModel>,        // voor /v1/messages
) : ApiServer {

    private val routes: Map<String, Route> = mapOf(
        "/predict" to PredictRoute(predictors),
        "/v1/messages" to MessagesRoute(chatModels.associateBy { it.name }),
    )

    override fun start(port: Int) {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0)
        server.createContext("/") { handle(it) }
        server.start()
        println("API op http://localhost:$port: " + routes.keys.joinToString { "POST $it" })
    }

    // Iedere aanvraag komt in de log: methode, pad, modelnaam en status.
    private fun handle(exchange: HttpExchange) {
        try {
            route(exchange)
        } finally {
            val model = exchange.getAttribute(MODEL_ATTRIBUTE) ?: "-"
            println("${exchange.requestMethod} ${exchange.requestURI.path} model=$model -> ${exchange.responseCode}")
        }
    }

    private fun route(exchange: HttpExchange) {
        val route = routes[exchange.requestURI.path]
        if (route == null) {
            sendJson(exchange, 404, mapOf("error" to "Onbekend pad"))
            return
        }

        fun fail(status: Int, message: String) = sendJson(exchange, status, route.errorBody(status, message))

        try {
            route.handle(exchange)
        } catch (error: HttpError) {
            fail(error.status, error.message.orEmpty())
        } catch (error: InvalidInputException) {
            fail(400, error.message.orEmpty())
        } catch (error: Exception) {
            System.err.println("Onverwachte fout: $error")
            // Is er al een status verstuurd, dan kan er geen foutmelding meer achteraan.
            if (exchange.responseCode == -1) fail(500, "Er ging iets mis op de server") else exchange.close()
        }
    }
}
