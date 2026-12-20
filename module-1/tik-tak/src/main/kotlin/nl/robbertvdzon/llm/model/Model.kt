package nl.robbertvdzon.llm.model

import nl.robbertvdzon.llm.common.Example
import nl.robbertvdzon.llm.common.Matrix

// Wat je nodig hebt om een model te gebruiken.
interface Model {
    // Een score per antwoord, nog voor softmax.
    fun scores(inputId: Int): DoubleArray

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
