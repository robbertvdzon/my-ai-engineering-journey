package nl.robbertvdzon.llm.messages

// Maakt van de tekst van een bericht de invoer voor een model. Ieder model kiest zijn eigen filter.
interface InputFilter {
    // Leeg als er niets bruikbaars overblijft.
    fun filter(text: String): String
}
