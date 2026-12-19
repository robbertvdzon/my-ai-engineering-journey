package nl.robbertvdzon.llm.training

import nl.robbertvdzon.llm.common.NetworkSlopes
import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.model.TrainableNetwork

interface NetworkTraining {
    // Het gemiddelde over de voorbeelden. Verandert het netwerk niet.
    fun calculateSlopes(model: TrainableNetwork, examples: List<VectorExample>): NetworkSlopes

    fun train(model: TrainableNetwork, examples: List<VectorExample>, epochs: Int)
}
