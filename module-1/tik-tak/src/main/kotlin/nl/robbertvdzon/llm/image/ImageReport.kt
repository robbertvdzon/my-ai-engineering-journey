package nl.robbertvdzon.llm.image

import nl.robbertvdzon.llm.common.Prediction
import nl.robbertvdzon.llm.common.SlopeComparison
import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.model.NetworkModel

interface ImageReport {
    // Controleert dat iedere tekening exact terugkomt uit haar getallen en print er een.
    fun printRoundTrip(drawings: List<Drawing>, exampleLabel: Int)

    // Print de aantallen per set en een paar originelen naast hun varianten.
    fun printDataset(dataset: ImageDataset, exampleLabels: List<Int>)

    // Print wat het model van een tekening met dit label maakt.
    fun printPrediction(label: Int, prediction: Prediction, loss: Double)

    // Print de gemeten en berekende hellingen, en stopt bij een te groot verschil.
    fun printSlopeComparisons(comparisons: List<SlopeComparison>)

    // Print de gemiddelde loss en het aantal juiste voorspellingen.
    fun printScore(moment: String, model: NetworkModel, examples: List<VectorExample>): Score

    // Print per voorbeeld het echte cijfer, de voorspelling en de kans op het echte cijfer.
    fun printResults(model: NetworkModel, examples: List<VectorExample>)
}
