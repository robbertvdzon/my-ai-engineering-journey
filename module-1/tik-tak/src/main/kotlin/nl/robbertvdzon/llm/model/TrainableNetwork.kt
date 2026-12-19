package nl.robbertvdzon.llm.model

import nl.robbertvdzon.llm.common.Matrix

// Een netwerk waarvan de gewichten en biases aangepast kunnen worden. Alleen nodig om te trainen.
interface TrainableNetwork : NetworkModel {
    val hiddenWeights: Matrix // invoer x verborgen
    val hiddenBiases: DoubleArray
    val outputWeights: Matrix // verborgen x uitvoer
    val outputBiases: DoubleArray
}
