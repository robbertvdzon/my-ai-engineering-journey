package nl.robbertvdzon.llm.api.impl

import com.sun.net.httpserver.HttpExchange
import nl.robbertvdzon.llm.inference.Predictor

// POST /predict: ons eigen, eenvoudige contract.
internal class PredictRoute(private val predictors: Map<String, Predictor>) : Route {

    override fun handle(exchange: HttpExchange) {
        val request = readJson(exchange)
        val predictor = predictors.requiredModel(exchange, request)
        val prediction = predictor.predictNextToken(request.requiredText("text"))

        sendJson(exchange, 200, mapOf("model" to request.requiredText("model"), "nextToken" to prediction.nextToken))
    }

    override fun errorBody(status: Int, message: String): Any = mapOf("error" to message)
}
