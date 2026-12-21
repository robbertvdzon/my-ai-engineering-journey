package nl.robbertvdzon.proeftuin

import com.sun.net.httpserver.HttpServer
import java.math.BigDecimal
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class B7Test {
    private fun <T> metServer(status: Int, body: String, wachtMs: Long = 0, proef: (String) -> T): T {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { uitwisseling ->
            uitwisseling.requestBody.readBytes()
            Thread.sleep(wachtMs)
            val bytes = body.toByteArray()
            uitwisseling.sendResponseHeaders(status, bytes.size.toLong())
            uitwisseling.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            return proef("http://127.0.0.1:${server.address.port}")
        } finally {
            server.stop(0)
        }
    }

    private fun antwoord(inhoud: String) =
        json.writeValueAsString(mapOf("choices" to listOf(mapOf("finish_reason" to "stop", "message" to mapOf("content" to inhoud)))))

    @Test
    fun `ongeldige model-JSON, time-out en onbeschikbaar model geven elk een eigen fout`() {
        metServer(200, antwoord("geen json")) { assertFailsWith<ModelFout.OngeldigeInhoud> { MlxClient(it).extractie("x") } }
        metServer(200, antwoord("{}"), wachtMs = 500) {
            assertFailsWith<ModelFout.Timeout> { MlxClient(it, Duration.ofMillis(50)).chat("s", "x") }
        }
        metServer(404, "onbekend model") { assertFailsWith<ModelFout.NietBeschikbaar> { MlxClient(it).chat("s", "x") } }
        val dicht = metServer(200, "") { it }
        assertFailsWith<ModelFout.NietBeschikbaar> { MlxClient(dicht).chat("s", "x") }
    }

    @Test
    fun `polisfilter kiest op categorie en datum, ook op de grensdagen`() {
        val bronnen = polissen()
        fun codes(categorie: String, datum: String) = bronnen.filter { it.geldtVoor(categorie, LocalDate.parse(datum)) }.map { it.code }
        assertEquals(listOf("W1"), codes("water", "2026-06-30"))
        assertEquals(listOf("W2"), codes("water", "2026-07-01"))
        assertEquals(listOf("D1"), codes("diefstal", "2026-07-01"))
        assertEquals(emptyList(), bronnen.filter { it.code != "W2" && it.geldtVoor("water", LocalDate.parse("2026-07-01")) })
    }

    @Test
    fun `bedrag zonder geldige bron is niet onderbouwd`() {
        val w2 = polissen().single { it.code == "W2" }
        val juist = BigDecimal("250")
        assertEquals("juist en onderbouwd", oordeel(leesPolisAntwoord("""{"bedrag":250,"broncode":"W2"}"""), juist, w2))
        assertEquals("juist maar niet onderbouwd", oordeel(leesPolisAntwoord("""{"bedrag":250,"broncode":"W1"}"""), juist, w2))
        assertEquals("juist maar niet onderbouwd", oordeel(leesPolisAntwoord("""{"bedrag":250,"broncode":"W2"}"""), juist, null))
        assertEquals("fout bedrag", oordeel(leesPolisAntwoord("""{"bedrag":150,"broncode":"W2"}"""), juist, w2))
        assertNull(leesPolisAntwoord("250 euro"))
    }
}
