package nl.robbertvdzon.tiktak.model.impl

import kotlin.math.exp
import kotlin.math.ln
import nl.robbertvdzon.tiktak.Example
import nl.robbertvdzon.tiktak.model.Matrix
import nl.robbertvdzon.tiktak.model.TrainableModel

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
        examples.map { loss(probabilities(it.inputId), it.targetId) }.average()

    // Een score per mogelijk antwoord: de rij van E bij deze invoer, maal W.
    private fun scores(inputId: Int): DoubleArray {
        val inputEmbedding = embedding[inputId]

        return DoubleArray(outputCount) { outputId ->
            inputEmbedding.indices.sumOf { position ->
                inputEmbedding[position] * output[position][outputId]
            }
        }
    }

    // Maakt van scores kansen die samen 1.0 zijn.
    private fun softmax(scores: DoubleArray): DoubleArray {
        // De hoogste score eraf trekken verandert de kansen niet,
        // maar voorkomt dat exp() te groot wordt.
        val highest = scores.max()
        val exponents = scores.map { exp(it - highest) }
        val total = exponents.sum()

        return exponents.map { it / total }.toDoubleArray()
    }

    // Hoe minder kans op het juiste antwoord, hoe hoger de straf.
    private fun loss(probabilities: DoubleArray, targetId: Int): Double =
        -ln(probabilities[targetId])
}
