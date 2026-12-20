package nl.robbertvdzon.llm.transformer

import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.tokenizer.ContextWindow

// De afmetingen van de transformer, plus de seed van de begingewichten.
data class TransformerConfig(
    val vocabularySize: Int,
    val width: Int,        // aantal getallen per token
    val hiddenWidth: Int,  // breedte van de feedforwardlaag
    val contextLimit: Int, // zoveel tokens kan het model tegelijk lezen
    val seed: Int,
)

// De loss en voor ieder gewicht de helling.
class LossAndSlopes(val loss: Double, val slopes: Map<String, Matrix>)

// Een transformer met een blok en een attention-head.
interface Transformer {
    val config: TransformerConfig

    // Alle gewichten op naam. Trainen past deze getallen aan.
    val weights: Map<String, Matrix>

    // Per positie een score voor ieder token in de woordenschat.
    fun scores(inputIds: List<Int>): Matrix

    // De gemiddelde loss over alle posities van alle vensters, met de hellingen.
    fun lossAndSlopes(windows: List<ContextWindow>): LossAndSlopes
}

interface TransformerFactory {
    fun random(config: TransformerConfig): Transformer

    fun create(config: TransformerConfig, weights: Map<String, Matrix>): Transformer
}
