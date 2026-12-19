package nl.robbertvdzon.tiktak.training.impl

import nl.robbertvdzon.tiktak.Example
import nl.robbertvdzon.tiktak.model.Matrix
import nl.robbertvdzon.tiktak.model.TrainableModel
import nl.robbertvdzon.tiktak.training.Training

class TrainingService(private val learningRate: Double = 0.1) : Training {

    // Per gewicht: hoe verandert de loss als dit gewicht iets groter wordt?
    private class Slopes(val embedding: Matrix, val output: Matrix)

    override fun train(model: TrainableModel, examples: List<Example>, epochs: Int) {
        repeat(epochs) {
            // Eerst alle hellingen berekenen, pas daarna de gewichten aanpassen.
            val slopes = calculateSlopes(model, examples)
            adjust(model.embedding, slopes.embedding)
            adjust(model.output, slopes.output)
        }
    }

    // Backpropagation: reken van de fout in het antwoord terug naar ieder gewicht.
    private fun calculateSlopes(model: TrainableModel, examples: List<Example>): Slopes {
        val embeddingSlopes = zerosLike(model.embedding)
        val outputSlopes = zerosLike(model.output)

        for ((inputId, targetId) in examples) {
            // De fout per antwoord: de kans die het model gaf, min de kans die het had moeten zijn.
            val error = model.probabilities(inputId)
            error[targetId] -= 1.0

            val inputEmbedding = model.embedding[inputId]

            for (position in inputEmbedding.indices) {
                for (outputId in error.indices) {
                    // W werd vermenigvuldigd met de embedding, E met W.
                    outputSlopes[position][outputId] += inputEmbedding[position] * error[outputId] / examples.size
                }

                val sum = error.indices.sumOf { outputId -> model.output[position][outputId] * error[outputId] }
                embeddingSlopes[inputId][position] += sum / examples.size
            }
        }

        return Slopes(embeddingSlopes, outputSlopes)
    }

    // Zet ieder gewicht een klein stapje tegen de helling in.
    private fun adjust(weights: Matrix, slopes: Matrix) {
        for (row in weights.indices) {
            for (column in weights[row].indices) {
                weights[row][column] -= learningRate * slopes[row][column]
            }
        }
    }

    private fun zerosLike(matrix: Matrix): Matrix =
        Array(matrix.size) { row -> DoubleArray(matrix[row].size) }
}
