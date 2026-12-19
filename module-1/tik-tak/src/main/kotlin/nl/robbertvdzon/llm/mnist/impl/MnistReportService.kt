package nl.robbertvdzon.llm.mnist.impl

import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.mnist.MNIST_SIZE
import nl.robbertvdzon.llm.mnist.MnistReport
import nl.robbertvdzon.llm.model.NetworkModel

class MnistReportService : MnistReport {

    // '#' is donker ingekleurd, '+' licht, '.' leeg.
    override fun printImage(example: VectorExample) {
        example.inputs.toList().chunked(MNIST_SIZE).forEach { row ->
            println(row.joinToString("") { if (it > 0.5) "#" else if (it > 0.1) "+" else "." })
        }
    }

    override fun printScore(name: String, model: NetworkModel, examples: List<VectorExample>) {
        val predictions = examples.map { model.forward(it.inputs) to it.targetId }
        val loss = predictions.map { (prediction, targetId) -> model.loss(prediction, targetId) }.average()
        val correct = predictions.count { (prediction, targetId) -> prediction.predictedId == targetId }

        val percentage = "%.1f".format(correct * 100.0 / examples.size)
        println("$name: $correct van ${examples.size} goed ($percentage%), loss ${"%.4f".format(loss)}")
    }

    override fun printMistakes(model: NetworkModel, examples: List<VectorExample>, count: Int) {
        examples.asSequence()
            .map { it to model.forward(it.inputs) }
            .filter { (example, prediction) -> prediction.predictedId != example.targetId }
            .distinctBy { (example, _) -> example.targetId }
            .take(count)
            .forEach { (example, prediction) ->
                val chance = "%.1f".format(prediction.probabilities[example.targetId] * 100)
                println(
                    "\nEcht ${example.targetId}, voorspeld ${prediction.predictedId}, " +
                        "kans op ${example.targetId}: $chance%"
                )
                printImage(example)
            }
    }
}
