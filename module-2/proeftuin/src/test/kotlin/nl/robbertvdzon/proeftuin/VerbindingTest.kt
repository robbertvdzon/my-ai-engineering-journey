package nl.robbertvdzon.proeftuin

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.io.PrintStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class VerbindingTest {
    /** Regressie: een verbroken verbinding stopte de CLI met een onafgevangen I/O-exceptie. */
    @Test
    fun `verbroken stream wordt als onvolledig afgewezen en de volgende proef draait door`() {
        val compleet =
            """{"categorie":"water","datum":{"dag":8,"maand":5,"jaar":null},"object":"parket","bedrag":null}"""
        fun regel(klaar: Boolean, inhoud: String) = json.writeValueAsString(
            mapOf("message" to mapOf("content" to inhoud), "done" to klaar, "done_reason" to if (klaar) "stop" else null),
        ) + "\n"

        ServerSocket(0, 2, InetAddress.getLoopbackAddress()).use { server ->
            val serverthread = thread {
                // Eerste aanvraag: een compleet ogend antwoord, daarna dicht zonder done=true en zonder slot-chunk.
                server.accept().use { beantwoord(it, regel(false, compleet), netjesAfsluiten = false) }
                server.accept().use { beantwoord(it, regel(true, compleet), netjesAfsluiten = true) }
            }
            val client = Ollama(basis = "http://127.0.0.1:${server.localPort}")
            val uitvoer = ByteArrayOutputStream()
            val origineel = System.out
            System.setOut(PrintStream(uitvoer, true, "UTF-8"))
            try {
                run("afgebroken", testmeldingen[0], Instellingen(stream = true), client)
                run("volgende", testmeldingen[0], Instellingen(stream = true), client)
            } finally {
                System.setOut(origineel)
            }
            serverthread.join(5_000)

            val (eerste, tweede) = uitvoer.toString("UTF-8").split("[volgende]")
            assertContains(eerste, "contract: ONGELDIG (onvolledig: verbinding verbroken")
            assertFalse("GEACCEPTEERD" in eerste)
            assertContains(tweede, "applicatie: GEACCEPTEERD")
        }
    }

    private fun beantwoord(socket: Socket, inhoud: String, netjesAfsluiten: Boolean) {
        leesVerzoek(socket)
        val uit: OutputStream = socket.getOutputStream()
        val bytes = inhoud.toByteArray()
        uit.write("HTTP/1.1 200 OK\r\nContent-Type: application/x-ndjson\r\nTransfer-Encoding: chunked\r\nConnection: close\r\n\r\n".toByteArray())
        uit.write("${bytes.size.toString(16)}\r\n".toByteArray())
        uit.write(bytes)
        uit.write("\r\n".toByteArray())
        if (netjesAfsluiten) uit.write("0\r\n\r\n".toByteArray())
        uit.flush()
    }

    /** Leest het hele verzoek, zodat het sluiten van de socket niet al het versturen verstoort. */
    private fun leesVerzoek(socket: Socket) {
        val in_ = socket.getInputStream()
        val kop = StringBuilder()
        while (!kop.endsWith("\r\n\r\n")) kop.append(in_.read().takeIf { it >= 0 }?.toChar() ?: return)
        val lengte = Regex("(?i)content-length: *(\\d+)").find(kop)?.groupValues?.get(1)?.toInt() ?: 0
        in_.readNBytes(lengte)
    }
}
