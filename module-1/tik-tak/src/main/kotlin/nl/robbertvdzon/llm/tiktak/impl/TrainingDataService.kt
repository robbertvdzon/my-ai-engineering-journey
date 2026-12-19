package nl.robbertvdzon.llm.tiktak.impl

import nl.robbertvdzon.llm.common.Example
import nl.robbertvdzon.llm.tiktak.TrainingData
import nl.robbertvdzon.llm.tiktak.TrainingRow

// Zet regels met woorden om naar voorbeelden met ID's.
// Iedere combinatie van invoerwoorden krijgt een eigen invoer-ID.
class TrainingDataService(
    override val words: List<String>,
    rows: List<TrainingRow>,
) : TrainingData {

    // Het aantal invoerwoorden per regel.
    private val contextSize = rows.first().inputs.size

    // Bij 2 woorden en 2 invoerwoorden: 2 x 2 = 4 mogelijke invoeren.
    override val inputCount = (1..contextSize).fold(1) { count, _ -> count * words.size }

    override val examples: List<Example> = rows.map { row ->
        require(row.inputs.size == contextSize) { "Iedere regel moet $contextSize invoerwoorden hebben: $row" }
        Example(inputId(row.inputs), wordId(row.expected))
    }

    // Het omgekeerde van inputId, als leesbare tekst.
    override fun inputName(inputId: Int): String {
        var rest = inputId
        val names = List(contextSize) {
            val word = words[rest % words.size]
            rest /= words.size
            word
        }
        return names.reversed().joinToString(" ")
    }

    // Het ID van een woord is zijn positie in de woordenlijst.
    private fun wordId(word: String): Int {
        val id = words.indexOf(word)
        require(id >= 0) { "Onbekend woord: $word" }
        return id
    }

    // Meerdere woorden als een getal, zoals cijfers in een getal.
    // Voorbeeld met tik = 0 en tak = 1: "tak tik" wordt 1 x 2 + 0 = 2.
    private fun inputId(inputs: List<String>): Int =
        inputs.fold(0) { id, word -> id * words.size + wordId(word) }
}
