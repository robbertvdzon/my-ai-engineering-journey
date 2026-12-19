package nl.robbertvdzon.tiktak

interface Training {
    // Een epoch is een ronde langs alle voorbeelden.
    fun train(model: TrainableModel, examples: List<Example>, epochs: Int)
}
