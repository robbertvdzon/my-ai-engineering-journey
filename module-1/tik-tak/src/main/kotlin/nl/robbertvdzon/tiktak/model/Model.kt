package nl.robbertvdzon.tiktak.model

import nl.robbertvdzon.tiktak.Example

// Een tabel met getallen: matrix[rij][kolom].
typealias Matrix = Array<DoubleArray>

// De afmetingen van een model.
data class ModelConfig(
    val inputCount: Int,     // aantal mogelijke invoeren
    val embeddingWidth: Int, // aantal getallen waarmee een invoer beschreven wordt
    val outputCount: Int,    // aantal mogelijke antwoorden
)

// Wat je nodig hebt om een model te gebruiken.
interface Model {
    // De kans op ieder antwoord.
    fun probabilities(inputId: Int): DoubleArray

    // Het antwoord met de hoogste kans.
    fun predict(inputId: Int): Int

    // De gemiddelde straf over de voorbeelden: hoe lager, hoe beter.
    fun averageLoss(examples: List<Example>): Double
}

// Een model waarvan ook de gewichten aangepast kunnen worden. Alleen nodig om te trainen.
interface TrainableModel : Model {
    val embedding: Matrix // E: inputCount rijen x embeddingWidth kolommen
    val output: Matrix    // W: embeddingWidth rijen x outputCount kolommen
}
