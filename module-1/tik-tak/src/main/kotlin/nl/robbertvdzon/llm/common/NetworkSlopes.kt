package nl.robbertvdzon.llm.common

// Hellingen in dezelfde vorm als de gewichten en biases van het netwerk.
class NetworkSlopes(
    val hiddenWeights: Matrix,
    val hiddenBiases: DoubleArray,
    val outputWeights: Matrix,
    val outputBiases: DoubleArray,
)
