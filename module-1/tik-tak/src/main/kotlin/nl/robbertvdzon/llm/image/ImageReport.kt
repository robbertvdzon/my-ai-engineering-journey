package nl.robbertvdzon.llm.image

import nl.robbertvdzon.llm.common.Prediction

interface ImageReport {
    // Controleert dat iedere tekening exact terugkomt uit haar getallen en print er een.
    fun printRoundTrip(drawings: List<Drawing>, exampleLabel: Int)

    // Print de aantallen per set en een paar originelen naast hun varianten.
    fun printDataset(dataset: ImageDataset, exampleLabels: List<Int>)

    // Print wat het model van een tekening met dit label maakt.
    fun printPrediction(label: Int, prediction: Prediction, loss: Double)
}
