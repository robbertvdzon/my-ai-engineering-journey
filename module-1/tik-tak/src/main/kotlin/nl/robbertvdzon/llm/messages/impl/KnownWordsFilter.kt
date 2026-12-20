package nl.robbertvdzon.llm.messages.impl

import nl.robbertvdzon.llm.messages.InputFilter

private val NOT_PART_OF_A_WORD = Regex("[^\\p{L}\\p{N}]+")

// Houdt alleen de losse, bekende woorden over, in hun oorspronkelijke volgorde.
// Hoofdletters en leestekens tellen niet; "takje" is niet "tak".
class KnownWordsFilter(private val knownWords: Set<String>) : InputFilter {

    override fun filter(text: String): String =
        text.lowercase()
            .split(NOT_PART_OF_A_WORD)
            .filter { it in knownWords }
            .joinToString(" ")
}
