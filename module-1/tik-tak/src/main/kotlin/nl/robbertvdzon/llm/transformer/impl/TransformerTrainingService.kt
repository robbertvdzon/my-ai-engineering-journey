package nl.robbertvdzon.llm.transformer.impl

import nl.robbertvdzon.llm.tokenizer.ContextWindow
import nl.robbertvdzon.llm.transformer.Transformer
import nl.robbertvdzon.llm.transformer.TransformerTraining
import kotlin.math.pow
import kotlin.math.sqrt

private const val MOMENTUM = 0.9
private const val SPREAD = 0.99

// Trainen met Adam: een stapje tegen de helling in, met een eigen stapgrootte per gewicht.
class TransformerTrainingService : TransformerTraining {

    override fun train(model: Transformer, windows: List<ContextWindow>, steps: Int, learningRate: Double) {
        // Per gewicht het voortschrijdend gemiddelde van de helling en van de helling in het kwadraat.
        val means = model.weights.mapValues { (_, w) -> matrix(w.size, w[0].size) }
        val squares = model.weights.mapValues { (_, w) -> matrix(w.size, w[0].size) }

        for (step in 1..steps) {
            val slopes = model.lossAndSlopes(windows).slopes

            model.weights.forEach { (name, weight) ->
                val slope = slopes.getValue(name)
                val mean = means.getValue(name)
                val square = squares.getValue(name)

                for (i in weight.indices) for (j in weight[i].indices) {
                    mean[i][j] = MOMENTUM * mean[i][j] + (1 - MOMENTUM) * slope[i][j]
                    square[i][j] = SPREAD * square[i][j] + (1 - SPREAD) * slope[i][j] * slope[i][j]

                    val correctedMean = mean[i][j] / (1 - MOMENTUM.pow(step))
                    val correctedSquare = square[i][j] / (1 - SPREAD.pow(step))
                    weight[i][j] -= learningRate * correctedMean / (sqrt(correctedSquare) + 1e-8)
                }
            }
        }
    }
}
