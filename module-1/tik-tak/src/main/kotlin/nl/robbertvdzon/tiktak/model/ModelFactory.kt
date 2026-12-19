package nl.robbertvdzon.tiktak.model

interface ModelFactory {
    // Een nieuw model met willekeurige gewichten. Zelfde seed, zelfde gewichten.
    fun random(config: ModelConfig, seed: Int): TrainableModel
}
