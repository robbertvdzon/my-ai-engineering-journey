package nl.robbertvdzon.proeftuin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BenchmarkTest {
    private val ontwikkel = leesSet("ontwikkel")
    private val eind = leesSet("eind")

    @Test
    fun `sets hebben de afgesproken opbouw en overlappen niet`() {
        assertEquals(mapOf("gewoon" to 50, "correctie" to 20, "datum" to 15, "onduidelijk" to 15), ontwikkel.groupingBy { it.soort }.eachCount())
        assertEquals(50, eind.size)
        val alle = ontwikkel + eind
        assertEquals(alle.size, alle.map { it.id }.toSet().size)
        assertEquals(alle.size, alle.map { it.tekst }.toSet().size)
    }

    @Test
    fun `referenties zijn consistent met de tekst`() {
        for (d in ontwikkel + eind) {
            assertTrue(d.verwacht.categorie == null || d.verwacht.categorie in categorieen, d.id)
            d.verwacht.datum.jaar?.let { assertTrue("$it" in d.tekst, d.id) }
            d.verwacht.bedrag?.let { bedrag ->
                val getallen = Regex("\\d[\\d.]*(,\\d+)?").findAll(d.tekst)
                    .map { it.value.trimEnd('.').replace(".", "").replace(",", ".") }.mapNotNull { it.toBigDecimalOrNull() }
                assertTrue(getallen.any { it.compareTo(bedrag) == 0 }, d.id)
            }
        }
    }

    @Test
    fun `beoordeling telt velden, jaartal en ongeldige uitvoer`() {
        val dossier = leesDossier("D99|water|8.5.|parket|-|Mijn parket uit 2019 is op 8 mei beschadigd door lekkage.")
        fun antwoord(objectNaam: String, jaar: Int?) = Antwoord(
            """{"categorie":"water","datum":{"dag":8,"maand":5,"jaar":$jaar},"object":"$objectNaam","bedrag":null}""",
            true, "stop", 1,
        )
        assertTrue(beoordeel(dossier, antwoord("Mijn parket", null), null, 1.0).juist)
        val fout = beoordeel(dossier, antwoord("vloer", 2019), null, 1.0)
        assertEquals(setOf("datum", "object"), fout.fouten)
        assertTrue(fout.foutJaar)
        assertEquals(false, beoordeel(dossier, null, "weg", 1.0).juist)
        assertEquals(19.0, p95((1..20).map { it.toDouble() }))
    }
}
