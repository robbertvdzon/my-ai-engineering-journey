package nl.robbertvdzon.llm.model.impl

import kotlin.random.Random
import nl.robbertvdzon.llm.common.ModelConfig
import nl.robbertvdzon.llm.model.Matrix
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.model.TrainableModel

class ModelFactoryService : ModelFactory {

    // Kleine willekeurige gewichten tussen -0,1 en +0,1.
    override fun random(config: ModelConfig, seed: Int): TrainableModel {
        val random = Random(seed)
        fun randomMatrix(rows: Int, columns: Int): Matrix =
            Array(rows) { DoubleArray(columns) { random.nextDouble(-0.1, 0.1) } }

        return ModelService(
            embedding = randomMatrix(config.inputCount, config.embeddingWidth),
            output = randomMatrix(config.embeddingWidth, config.outputCount),
        )
    }
}
