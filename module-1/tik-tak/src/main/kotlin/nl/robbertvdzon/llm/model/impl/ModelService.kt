package nl.robbertvdzon.llm.model.impl

import nl.robbertvdzon.llm.common.Example
import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.model.TrainableModel

class ModelService constructor(
    override val embedding: Matrix,
    override val output: Matrix,
) : TrainableModel {

    private val outputCount = output.first().size

    override fun probabilities(inputId: Int): DoubleArray = softmax(scores(inputId))

    override fun predict(inputId: Int): Int {
        val probabilities = probabilities(inputId)
        return probabilities.indices.maxBy { probabilities[it] }
    }

    override fun averageLoss(examples: List<Example>): Double =
        examples.map { crossEntropy(probabilities(it.inputId), it.targetId) }.average()

    // Een score per mogelijk antwoord: de rij van E bij deze invoer, maal W.
    override fun scores(inputId: Int): DoubleArray {
        val inputEmbedding = embedding[inputId]

        return DoubleArray(outputCount) { outputId ->
            inputEmbedding.indices.sumOf { position ->
                inputEmbedding[position] * output[position][outputId]
            }
        }
    }
}
