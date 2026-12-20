package nl.robbertvdzon.llm.tokenizer.impl

import nl.robbertvdzon.llm.tokenizer.BEGIN_TOKEN
import nl.robbertvdzon.llm.tokenizer.END_TOKEN
import nl.robbertvdzon.llm.tokenizer.Tokenizer
import nl.robbertvdzon.llm.tokenizer.UNKNOWN_TOKEN

class TokenizerService(override val vocabulary: List<String>) : Tokenizer {

    private val beginId = idOf(BEGIN_TOKEN)
    private val endId = idOf(END_TOKEN)
    private val unknownId = idOf(UNKNOWN_TOKEN)

    // Woorden worden gescheiden door spaties.
    override fun encode(text: String): List<Int> {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val wordIds = words.map { word -> vocabulary.indexOf(word).takeIf { it >= 0 } ?: unknownId }

        return listOf(beginId) + wordIds + endId
    }

    private fun idOf(token: String): Int {
        val id = vocabulary.indexOf(token)
        require(id >= 0) { "De woordenschat mist $token" }
        return id
    }
}
