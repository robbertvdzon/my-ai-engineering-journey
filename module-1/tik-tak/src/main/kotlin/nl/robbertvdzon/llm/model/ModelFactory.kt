package nl.robbertvdzon.llm.model

import nl.robbertvdzon.llm.common.ModelConfig

interface ModelFactory {
    // Een nieuw model met willekeurige gewichten. Zelfde seed, zelfde gewichten.
    fun random(config: ModelConfig, seed: Int): TrainableModel
}
