package nl.robbertvdzon.llm.model.impl

import kotlin.random.Random
import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.common.ModelConfig
import nl.robbertvdzon.llm.common.NetworkConfig
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.model.TrainableModel
import nl.robbertvdzon.llm.model.TrainableNetwork

class ModelFactoryService : ModelFactory {

    // Kleine willekeurige gewichten tussen -0,1 en +0,1.
    override fun random(config: ModelConfig, seed: Int): TrainableModel {
        val random = Random(seed)

        return ModelService(
            embedding = randomMatrix(config.inputCount, config.embeddingWidth, random),
            output = randomMatrix(config.embeddingWidth, config.outputCount, random),
        )
    }

    override fun model(embedding: Matrix, output: Matrix): TrainableModel = ModelService(embedding, output)

    override fun randomNetwork(config: NetworkConfig, seed: Int): TrainableNetwork {
        val random = Random(seed)

        return NetworkModelService(
            hiddenWeights = randomMatrix(config.inputCount, config.hiddenCount, random),
            hiddenBiases = DoubleArray(config.hiddenCount),
            outputWeights = randomMatrix(config.hiddenCount, config.outputCount, random),
            outputBiases = DoubleArray(config.outputCount),
        )
    }

    override fun network(
        hiddenWeights: Matrix,
        hiddenBiases: DoubleArray,
        outputWeights: Matrix,
        outputBiases: DoubleArray,
    ): TrainableNetwork = NetworkModelService(hiddenWeights, hiddenBiases, outputWeights, outputBiases)

    private fun randomMatrix(rows: Int, columns: Int, random: Random): Matrix =
        Array(rows) { DoubleArray(columns) { random.nextDouble(-0.1, 0.1) } }
}
