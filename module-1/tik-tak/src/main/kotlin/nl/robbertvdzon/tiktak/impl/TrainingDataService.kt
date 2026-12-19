package nl.robbertvdzon.tiktak.impl

import nl.robbertvdzon.tiktak.Example
import nl.robbertvdzon.tiktak.TrainingData

// Twee tokens context: de eerste twee tokens van ieder drietal voorspellen het derde.
class TrainingDataService : TrainingData {

    override val words = listOf("tik", "tak")

    // Ieder paar woorden is een eigen invoer: 0 = tik tik, 1 = tik tak, 2 = tak tik, 3 = tak tak.
    override val inputCount = words.size * words.size

    override fun examples(text: String): List<Example> =
        tokenize(text).windowed(3).map { (first, second, third) -> Example(pairId(first, second), third) }

    override fun inputName(inputId: Int): String =
        "${words[inputId / words.size]} ${words[inputId % words.size]}"

    // "tik tak" wordt [0, 1].
    private fun tokenize(text: String): List<Int> =
        text.split(" ").map { word ->
            val id = words.indexOf(word)
            require(id >= 0) { "Onbekend woord: $word" }
            id
        }

    private fun pairId(first: Int, second: Int): Int = first * words.size + second
}
