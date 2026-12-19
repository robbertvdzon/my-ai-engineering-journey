package nl.robbertvdzon.tiktak

// Een trainingsvoorbeeld: bij deze invoer hoort dit antwoord.
data class Example(val inputId: Int, val targetId: Int)

// De woorden en de voorbeelden waarop getraind wordt.
interface TrainingData {
    // De woorden die het model kent. Het ID van een woord is zijn positie in deze lijst.
    val words: List<String>

    // Het aantal verschillende invoeren.
    val inputCount: Int

    // Maakt van een tekst trainingsvoorbeelden.
    fun examples(text: String): List<Example>

    // De invoer als leesbare tekst.
    fun inputName(inputId: Int): String
}
