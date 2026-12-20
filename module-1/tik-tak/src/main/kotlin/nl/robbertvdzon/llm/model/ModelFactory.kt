package nl.robbertvdzon.llm.model

import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.common.ModelConfig
import nl.robbertvdzon.llm.common.NetworkConfig

interface ModelFactory {
    // Een nieuw model met willekeurige gewichten. Zelfde seed, zelfde gewichten.
    fun random(config: ModelConfig, seed: Int): TrainableModel

    // Een model met bestaande gewichten.
    fun model(embedding: Matrix, output: Matrix): TrainableModel

    // Een nieuw netwerk met willekeurige gewichten en biases op 0.
    fun randomNetwork(config: NetworkConfig, seed: Int): TrainableNetwork

    // Een netwerk met bestaande gewichten, bijvoorbeeld uit een opgeslagen bestand.
    fun network(
        hiddenWeights: Matrix,
        hiddenBiases: DoubleArray,
        outputWeights: Matrix,
        outputBiases: DoubleArray,
    ): TrainableNetwork
}
