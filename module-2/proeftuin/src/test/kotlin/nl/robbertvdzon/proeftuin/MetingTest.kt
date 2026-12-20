package nl.robbertvdzon.proeftuin

import kotlin.test.Test
import kotlin.test.assertEquals

class MetingTest {
    @Test
    fun `mediaan en meetvelden uit het slotbericht`() {
        assertEquals(2.0, mediaan(listOf(3.0, 1.0, 2.0)))
        assertEquals(2.5, mediaan(listOf(4.0, 1.0, 2.0, 3.0)))
        val slot = """{"done":true,"done_reason":"stop","load_duration":5,"prompt_eval_count":66,"prompt_eval_cached_count":61,"eval_count":43,"eval_duration":1000000000}"""
        assertEquals(Meetvelden(5, 66, 61, 43, 1_000_000_000), voegSamen(sequenceOf(slot)).meetvelden)
        assertEquals(43.0, voegSamen(sequenceOf(slot)).meetvelden.tokensPerSeconde)
    }
}
