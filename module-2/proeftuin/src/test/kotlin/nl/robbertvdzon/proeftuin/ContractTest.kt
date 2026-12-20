package nl.robbertvdzon.proeftuin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val GOED =
    """{"categorie":"water","datum":{"dag":8,"maand":5,"jaar":null},"object":"parket","bedrag":null}"""

class ContractTest {
    @Test
    fun `geldig antwoord wordt gelezen`() {
        assertEquals(emptyList(), afwijkingen(leesExtractie(GOED), testmeldingen[0].verwacht))
    }

    @Test
    fun `vorm en typefouten zijn ongeldig`() {
        listOf(
            "```json\n$GOED\n```",
            "$GOED en nog wat",
            GOED.replace(""","bedrag":null""", ""),
            GOED.replace("\"water\"", "\"lekkage\""),
            GOED.replace("\"jaar\":null", "\"jaar\":\"2026\""),
            GOED.replace("\"dag\":8", "\"dag\":8.5"),
            GOED.replace("\"bedrag\":null", "\"bedrag\":\"750\""),
        ).forEach { assertFailsWith<OngeldigeUitvoer>(it) { leesExtractie(it) } }
    }

    @Test
    fun `verzonnen jaar is geldige JSON maar wordt afgewezen`() {
        val extractie = leesExtractie(GOED.replace("\"jaar\":null", "\"jaar\":2024"))
        assertFalse(jaarStaatInMelding(extractie, testmeldingen[0].tekst))
    }

    @Test
    fun `verkeerd gekoppeld jaar komt door de controle maar niet door de test`() {
        val extractie = leesExtractie(GOED.replace("\"jaar\":null", "\"jaar\":2019"))
        assertTrue(jaarStaatInMelding(extractie, testmeldingen[2].tekst))
        assertEquals(1, afwijkingen(extractie, testmeldingen[2].verwacht).size)
    }

    private fun regel(inhoud: String, klaar: Boolean, reden: String? = null) = json.writeValueAsString(
        mapOf("message" to mapOf("content" to inhoud), "done" to klaar, "done_reason" to reden),
    )

    @Test
    fun `stream wordt samengevoegd`() {
        val antwoord = voegSamen(sequenceOf(regel(GOED.take(20), false), regel(GOED.drop(20), false), regel("", true, "stop")))
        assertEquals(2, antwoord.fragmenten)
        assertEquals("water", valideer(antwoord).categorie)
    }

    @Test
    fun `afgebroken stream en tokenlimiet slagen niet, ook niet met complete JSON`() {
        assertFailsWith<OngeldigeUitvoer> { valideer(voegSamen(sequenceOf(regel(GOED, false)))) }
        assertFailsWith<OngeldigeUitvoer> { valideer(voegSamen(sequenceOf(regel(GOED, true, "length")))) }
    }
}
