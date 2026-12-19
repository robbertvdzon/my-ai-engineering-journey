package nl.robbertvdzon.llm.dashboard.impl

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import nl.robbertvdzon.llm.dashboard.DashboardServer
import nl.robbertvdzon.llm.dashboard.Measurement
import nl.robbertvdzon.llm.dashboard.RunSettings
import nl.robbertvdzon.llm.dashboard.TrainingSession
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder

// Een kleine webserver die alleen op deze computer bereikbaar is.
class DashboardServerService(private val session: TrainingSession) : DashboardServer {

    override fun start(port: Int) {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0)

        server.createContext("/") { exchange -> handle(exchange) }
        server.start()
        println("Dashboard: http://localhost:$port")
    }

    private fun handle(exchange: HttpExchange) {
        try {
            val path = exchange.requestURI.path
            val parameters = parameters(exchange)

            if (path == "/") {
                val page = requireNotNull(javaClass.getResource("/dashboard.html")) { "dashboard.html ontbreekt" }
                return send(exchange, 200, "text/html", page.readText())
            }
            // Alles wat iets verandert moet een POST zijn.
            if (path in ACTIONS) require(exchange.requestMethod == "POST") { "Gebruik POST" }

            val json = when (path) {
                "/state" -> state()
                "/predict" -> predict(parameters.getValue("pixels"))
                "/weights" -> weights(parameters.getValue("neuron").toInt())
                "/start" -> { session.start(settings(parameters)); state() }
                "/reset" -> { session.reset(settings(parameters)); state() }
                "/pause" -> { session.pause(); state() }
                "/resume" -> { session.resume(); state() }
                "/save" -> message(session.save())
                "/load" -> message(session.load())
                else -> return send(exchange, 404, "text/plain", "Niet gevonden")
            }
            send(exchange, 200, "application/json", json)
        } catch (error: Exception) {
            send(exchange, 400, "application/json", "{\"error\":${quote(error.message ?: "Onbekende fout")}}")
        }
    }

    // Parameters uit de URL (GET) of uit de inhoud (POST).
    private fun parameters(exchange: HttpExchange): Map<String, String> {
        val body = exchange.requestBody.readNBytes(10_000).decodeToString()
        val text = listOfNotNull(exchange.requestURI.rawQuery, body.ifEmpty { null }).joinToString("&")

        return text.split("&").filter { "=" in it }.associate { pair ->
            val (key, value) = pair.split("=", limit = 2)
            key to URLDecoder.decode(value, Charsets.UTF_8)
        }
    }

    private fun settings(parameters: Map<String, String>) = RunSettings(
        learningRate = parameters.getValue("learningRate").toDouble(),
        batchSize = parameters.getValue("batchSize").toInt(),
        epochs = parameters.getValue("epochs").toInt(),
        hiddenCount = parameters.getValue("hiddenCount").toInt(),
        variantsPerDrawing = parameters.getValue("variantsPerDrawing").toInt(),
        maxChangedPixels = parameters.getValue("maxChangedPixels").toInt(),
    )

    private fun state(): String {
        val state = session.state()
        val settings = state.settings

        return """{"status":${quote(state.status.name)},"statusText":${quote(state.status.text)},""" +
            """"epoch":${state.epoch},""" +
            """"settings":{"learningRate":${settings.learningRate},"batchSize":${settings.batchSize},""" +
            """"epochs":${settings.epochs},"hiddenCount":${settings.hiddenCount},""" +
            """"variantsPerDrawing":${settings.variantsPerDrawing},""" +
            """"maxChangedPixels":${settings.maxChangedPixels}},""" +
            """"measurements":${state.measurements.joinToString(",", "[", "]") { measurement(it) }}}"""
    }

    private fun measurement(m: Measurement) =
        """{"epoch":${m.epoch},"trainingLoss":${number(m.trainingLoss)},"trainingCorrect":${m.trainingCorrect},""" +
            """"trainingTotal":${m.trainingTotal},"validationLoss":${number(m.validationLoss)},""" +
            """"validationCorrect":${m.validationCorrect},"validationTotal":${m.validationTotal}}"""

    private fun predict(pixels: String): String {
        val values = pixels.split(",").map(String::toDouble).toDoubleArray()
        return """{"probabilities":${array(session.predict(values))}}"""
    }

    private fun weights(neuron: Int) =
        """{"weights":${array(session.inputWeights(neuron))},"largest":${number(session.largestInputWeight())}}"""

    private fun message(text: String) = """{"message":${quote(text)}}"""

    private fun array(values: DoubleArray) = values.joinToString(",", "[", "]") { number(it) }

    // JSON kent geen oneindig of NaN.
    private fun number(value: Double) = if (value.isFinite()) value.toString() else "null"

    private fun quote(text: String) =
        "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\""

    private fun send(exchange: HttpExchange, code: Int, type: String, content: String) {
        val bytes = content.toByteArray()
        exchange.responseHeaders.add("Content-Type", "$type; charset=utf-8")
        exchange.sendResponseHeaders(code, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private companion object {
        val ACTIONS = setOf("/start", "/reset", "/pause", "/resume", "/save", "/load")
    }
}
