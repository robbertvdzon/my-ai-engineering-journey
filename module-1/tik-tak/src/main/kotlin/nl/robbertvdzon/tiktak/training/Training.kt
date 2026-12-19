package nl.robbertvdzon.tiktak.training

import nl.robbertvdzon.tiktak.Example
import nl.robbertvdzon.tiktak.model.TrainableModel

interface Training {
    // Een epoch is een ronde langs alle voorbeelden.
    fun train(model: TrainableModel, examples: List<Example>, epochs: Int)
}
