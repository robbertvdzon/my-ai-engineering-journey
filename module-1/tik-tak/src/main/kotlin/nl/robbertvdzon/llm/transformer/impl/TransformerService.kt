package nl.robbertvdzon.llm.transformer.impl

import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.tokenizer.ContextWindow
import nl.robbertvdzon.llm.transformer.LossAndSlopes
import nl.robbertvdzon.llm.transformer.Transformer
import nl.robbertvdzon.llm.transformer.TransformerConfig
import nl.robbertvdzon.llm.transformer.TransformerFactory
import kotlin.random.Random

// Naam en vorm (rijen x kolommen) van iedere gewichtenmatrix.
private fun shapes(config: TransformerConfig): Map<String, Pair<Int, Int>> = with(config) {
    linkedMapOf(
        "embedding" to (vocabularySize to width),
        "attentionNorm" to (1 to width),
        "query" to (width to width),
        "key" to (width to width),
        "value" to (width to width),
        "attentionOutput" to (width to width),
        "feedForwardNorm" to (1 to width),
        "feedForwardIn" to (width to hiddenWidth),
        "feedForwardOut" to (hiddenWidth to width),
        "outputNorm" to (1 to width),
        "output" to (width to vocabularySize),
    )
}

class TransformerService(
    override val config: TransformerConfig,
    override val weights: Map<String, Matrix>,
) : Transformer {

    init {
        require(config.width % 2 == 0) { "RoPE werkt met paren, dus de breedte moet even zijn" }
        shapes(config).forEach { (name, shape) ->
            val weight = requireNotNull(weights[name]) { "Gewicht ontbreekt: $name" }
            require(weight.size == shape.first && weight[0].size == shape.second) { "Verkeerde vorm: $name" }
        }
    }

    override fun scores(inputIds: List<Int>): Matrix = forward(Tape(), nodes(), inputIds).value

    override fun lossAndSlopes(windows: List<ContextWindow>): LossAndSlopes {
        val nodes = nodes()
        val totalCount = windows.sumOf { it.targetIds.size }

        val loss = windows.sumOf { window ->
            val tape = Tape()
            val scores = forward(tape, nodes, window.inputIds)
            val windowLoss = tape.crossEntropy(scores, window.targetIds, totalCount)
            tape.backward()
            windowLoss
        }
        return LossAndSlopes(loss, nodes.mapValues { it.value.slope })
    }

    private fun nodes(): Map<String, Node> = weights.mapValues { Node(it.value) }

    private fun forward(tape: Tape, w: Map<String, Node>, inputIds: List<Int>): Node = with(tape) {
        require(inputIds.size in 1..config.contextLimit) { "De invoer moet 1 tot ${config.contextLimit} tokens zijn" }
        fun weight(name: String) = w.getValue(name)

        var x = lookup(weight("embedding"), inputIds)

        // Attention haalt informatie op uit eerdere posities.
        val normed = rmsNorm(x, weight("attentionNorm"))
        val attended = attention(
            queries = rope(times(normed, weight("query"))),
            keys = rope(times(normed, weight("key"))),
            values = times(normed, weight("value")),
        )
        x = plus(x, times(attended, weight("attentionOutput"))) // residual

        // De feedforwardlaag verwerkt iedere positie apart.
        val hidden = relu(times(rmsNorm(x, weight("feedForwardNorm")), weight("feedForwardIn")))
        x = plus(x, times(hidden, weight("feedForwardOut"))) // residual

        times(rmsNorm(x, weight("outputNorm")), weight("output"))
    }
}

class TransformerFactoryService : TransformerFactory {

    // Kleine willekeurige gewichten; de versterkingen van RMSNorm beginnen op 1.
    override fun random(config: TransformerConfig): Transformer {
        val random = Random(config.seed)
        val weights = shapes(config).mapValues { (name, shape) ->
            Array(shape.first) {
                DoubleArray(shape.second) { if (name.endsWith("Norm")) 1.0 else random.nextDouble(-0.3, 0.3) }
            }
        }
        return TransformerService(config, weights)
    }

    override fun create(config: TransformerConfig, weights: Map<String, Matrix>): Transformer =
        TransformerService(config, weights)
}
