package nl.robbertvdzon.llm.model.impl

import nl.robbertvdzon.llm.common.Prediction
import nl.robbertvdzon.llm.model.Matrix
import nl.robbertvdzon.llm.model.NetworkModel
import kotlin.math.max

// weights[van][naar]: het gewicht van een invoer naar een neuron in de volgende laag.
class NetworkModelService(
    private val hiddenWeights: Matrix, // invoer x verborgen
    private val hiddenBiases: DoubleArray,
    private val outputWeights: Matrix, // verborgen x uitvoer
    private val outputBiases: DoubleArray,
) : NetworkModel {

    override val weightCount = (hiddenWeights + outputWeights).sumOf { it.size }
    override val biasCount = hiddenBiases.size + outputBiases.size

    override fun forward(inputs: DoubleArray): Prediction {
        require(inputs.size == hiddenWeights.size) { "Verwacht ${hiddenWeights.size} invoerwaarden" }

        // ReLU: positief blijft, negatief wordt 0.
        val hidden = layer(inputs, hiddenWeights, hiddenBiases).map { max(0.0, it) }.toDoubleArray()
        // Op de uitvoerlaag geen ReLU: softmax kan ook met negatieve scores overweg.
        val scores = layer(hidden, outputWeights, outputBiases)

        return Prediction(hidden, scores, softmax(scores))
    }

    override fun loss(prediction: Prediction, targetId: Int): Double =
        crossEntropy(prediction.probabilities, targetId)

    // Ieder neuron: de gewogen som van alle invoerwaarden, plus zijn bias.
    private fun layer(inputs: DoubleArray, weights: Matrix, biases: DoubleArray): DoubleArray =
        DoubleArray(biases.size) { neuron ->
            inputs.indices.sumOf { input -> inputs[input] * weights[input][neuron] } + biases[neuron]
        }
}
