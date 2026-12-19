package nl.robbertvdzon.llm.model

import nl.robbertvdzon.llm.common.Prediction

// Een netwerk dat een rij getallen als invoer neemt: invoer -> verborgen laag -> scores.
interface NetworkModel {
    val weightCount: Int
    val biasCount: Int

    fun forward(inputs: DoubleArray): Prediction

    // De straf voor deze voorspelling als targetId het juiste antwoord is.
    fun loss(prediction: Prediction, targetId: Int): Double
}
