package nl.robbertvdzon.llm.training.impl

import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.common.NetworkSlopes
import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.model.TrainableNetwork
import nl.robbertvdzon.llm.training.NetworkTraining

class NetworkTrainingService(private val learningRate: Double = 0.1) : NetworkTraining {

    override fun train(model: TrainableNetwork, examples: List<VectorExample>, epochs: Int) {
        repeat(epochs) {
            // Eerst alle hellingen berekenen, pas daarna alles in een keer aanpassen.
            val slopes = calculateSlopes(model, examples)
            adjust(model.hiddenWeights, slopes.hiddenWeights)
            adjust(model.hiddenBiases, slopes.hiddenBiases)
            adjust(model.outputWeights, slopes.outputWeights)
            adjust(model.outputBiases, slopes.outputBiases)
        }
    }

    override fun calculateSlopes(model: TrainableNetwork, examples: List<VectorExample>): NetworkSlopes {
        val slopes = NetworkSlopes(
            hiddenWeights = zerosLike(model.hiddenWeights),
            hiddenBiases = DoubleArray(model.hiddenBiases.size),
            outputWeights = zerosLike(model.outputWeights),
            outputBiases = DoubleArray(model.outputBiases.size),
        )
        examples.forEach { addSlopes(model, it, examples.size, slopes) }
        return slopes
    }

    // Backpropagation: telt het aandeel van een voorbeeld op bij het gemiddelde.
    private fun addSlopes(model: TrainableNetwork, example: VectorExample, count: Int, slopes: NetworkSlopes) {
        val prediction = model.forward(example.inputs)

        // 1. Uitvoersignaal: de kansen, met 1 eraf bij het juiste antwoord.
        val outputSignal = prediction.probabilities.copyOf()
        outputSignal[example.targetId] -= 1.0

        // 2. Uitvoerlaag.
        for (output in outputSignal.indices) {
            slopes.outputBiases[output] += outputSignal[output] / count
            for (neuron in prediction.hidden.indices) {
                slopes.outputWeights[neuron][output] += prediction.hidden[neuron] * outputSignal[output] / count
            }
        }

        // 3. Terug naar de verborgen neuronen. Stond ReLU uit, dan is het signaal 0.
        val hiddenSignal = DoubleArray(prediction.hidden.size) { neuron ->
            if (prediction.hidden[neuron] > 0.0) {
                outputSignal.indices.sumOf { output -> model.outputWeights[neuron][output] * outputSignal[output] }
            } else {
                0.0
            }
        }

        // 4. Verborgen laag.
        for (neuron in hiddenSignal.indices) {
            slopes.hiddenBiases[neuron] += hiddenSignal[neuron] / count
            for (input in example.inputs.indices) {
                slopes.hiddenWeights[input][neuron] += example.inputs[input] * hiddenSignal[neuron] / count
            }
        }
    }

    // Zet iedere waarde een klein stapje tegen de helling in.
    private fun adjust(values: DoubleArray, slopes: DoubleArray) {
        for (index in values.indices) {
            values[index] -= learningRate * slopes[index]
        }
    }

    private fun adjust(weights: Matrix, slopes: Matrix) {
        for (row in weights.indices) {
            adjust(weights[row], slopes[row])
        }
    }

    private fun zerosLike(matrix: Matrix): Matrix =
        Array(matrix.size) { row -> DoubleArray(matrix[row].size) }
}
