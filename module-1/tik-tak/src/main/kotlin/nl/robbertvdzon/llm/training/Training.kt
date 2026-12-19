package nl.robbertvdzon.llm.training

import nl.robbertvdzon.llm.common.Example
import nl.robbertvdzon.llm.model.TrainableModel

interface Training {
    // Een epoch is een ronde langs alle voorbeelden.
    fun train(model: TrainableModel, examples: List<Example>, epochs: Int)
}
