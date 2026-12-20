package nl.robbertvdzon.proeftuin

import kotlin.test.Test
import kotlin.test.assertEquals

class TrainingsdataTest {
    private val train = leesSet("b6-train")
    private val valid = leesSet("b6-valid")
    private val eind = leesSet("b6-eind")

    @Test
    fun `aantallen kloppen en geen melding staat in twee sets`() {
        assertEquals(listOf(60, 15, 20), listOf(train.size, valid.size, eind.size))
        val alle = train + valid + eind + leesSet("ontwikkel") + leesSet("eind")
        val nieuw = train + valid + eind
        assertEquals(nieuw.size, nieuw.map { it.id }.toSet().size)
        for (d in nieuw) assertEquals(1, alle.count { it.tekst == d.tekst }, d.id)
    }

    @Test
    fun `elk referentieantwoord voldoet aan het contract en aan de eigen beoordeling`() {
        for (d in train + valid + eind) {
            val antwoord = json.readTree(chatregel(d))["messages"][2]["content"].asText()
            assertEquals(emptySet(), foutieveVelden(leesExtractie(antwoord), d), d.id)
        }
    }
}
