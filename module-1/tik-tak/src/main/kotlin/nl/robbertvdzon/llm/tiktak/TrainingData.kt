package nl.robbertvdzon.llm.tiktak

import nl.robbertvdzon.llm.common.Example

// De woorden en de voorbeelden waarop getraind wordt.
interface TrainingData {
    // De woorden die het model kent. Het ID van een woord is zijn positie in deze lijst.
    val words: List<String>

    // Het aantal verschillende invoeren.
    val inputCount: Int

    // De voorbeelden waarop getraind wordt.
    val examples: List<Example>

    // De invoer als leesbare tekst.
    fun inputName(inputId: Int): String
}
