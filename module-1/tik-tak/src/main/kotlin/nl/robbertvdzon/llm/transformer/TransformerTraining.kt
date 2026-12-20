package nl.robbertvdzon.llm.transformer

import nl.robbertvdzon.llm.tokenizer.ContextWindow

interface TransformerTraining {
    fun train(model: Transformer, windows: List<ContextWindow>, steps: Int, learningRate: Double)
}
