package nl.robbertvdzon.llm.training.impl

import nl.robbertvdzon.llm.common.SlopeComparison
import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.model.TrainableNetwork
import nl.robbertvdzon.llm.training.NetworkTraining
import nl.robbertvdzon.llm.training.SlopeCheck

private const val STEP = 0.00001

class SlopeCheckService(private val training: NetworkTraining) : SlopeCheck {

    override fun compare(model: TrainableNetwork, example: VectorExample): List<SlopeComparison> {
        val calculated = training.calculateSlopes(model, listOf(example))

        // Kies het neuron dat het sterkst aanstaat: ver van het nulpunt van ReLU,
        // zodat de proefstappen het niet aan of uit zetten.
        val hidden = model.forward(example.inputs).hidden
        val neuron = hidden.indices.maxBy { hidden[it] }
        check(hidden[neuron] > 0.001) { "Geen neuron dat duidelijk aanstaat" }
        // Een ingekleurde pixel, want het gewicht van een lege pixel heeft helling 0.
        val input = example.inputs.indices.first { example.inputs[it] > 0.0 }
        val output = example.targetId

        fun measure(values: DoubleArray, index: Int): Double {
            val original = values[index]

            values[index] = original + STEP
            val lossPlus = model.loss(model.forward(example.inputs), example.targetId)

            values[index] = original - STEP
            val lossMin = model.loss(model.forward(example.inputs), example.targetId)

            values[index] = original
            return (lossPlus - lossMin) / (2 * STEP)
        }

        return listOf(
            SlopeComparison(
                "verborgen gewicht [$input][$neuron]",
                measure(model.hiddenWeights[input], neuron),
                calculated.hiddenWeights[input][neuron],
            ),
            SlopeComparison(
                "verborgen bias [$neuron]",
                measure(model.hiddenBiases, neuron),
                calculated.hiddenBiases[neuron],
            ),
            SlopeComparison(
                "uitvoergewicht [$neuron][$output]",
                measure(model.outputWeights[neuron], output),
                calculated.outputWeights[neuron][output],
            ),
            SlopeComparison(
                "uitvoerbias [$output]",
                measure(model.outputBiases, output),
                calculated.outputBiases[output],
            ),
        )
    }
}
