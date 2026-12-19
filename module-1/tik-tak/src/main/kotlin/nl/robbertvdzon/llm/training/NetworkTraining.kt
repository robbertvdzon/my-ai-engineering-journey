package nl.robbertvdzon.llm.training

import nl.robbertvdzon.llm.common.NetworkSlopes
import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.model.TrainableNetwork

interface NetworkTraining {
    // Het gemiddelde over de voorbeelden. Verandert het netwerk niet.
    fun calculateSlopes(model: TrainableNetwork, examples: List<VectorExample>): NetworkSlopes

    // Na iedere batch volgt een update. De laatste batch mag kleiner zijn.
    // Zonder batchSize vormen alle voorbeelden samen een batch.
    fun train(
        model: TrainableNetwork,
        examples: List<VectorExample>,
        epochs: Int,
        learningRate: Double,
        batchSize: Int = examples.size,
    )
}
