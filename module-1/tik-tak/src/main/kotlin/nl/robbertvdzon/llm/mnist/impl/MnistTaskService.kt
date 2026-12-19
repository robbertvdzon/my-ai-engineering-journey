package nl.robbertvdzon.llm.mnist.impl

import nl.robbertvdzon.llm.common.NetworkConfig
import nl.robbertvdzon.llm.mnist.MNIST_CLASSES
import nl.robbertvdzon.llm.mnist.MNIST_SIZE
import nl.robbertvdzon.llm.mnist.MnistConfig
import nl.robbertvdzon.llm.mnist.MnistData
import nl.robbertvdzon.llm.mnist.MnistReport
import nl.robbertvdzon.llm.mnist.MnistTask
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.training.NetworkTraining
import kotlin.random.Random

class MnistTaskService(
    private val data: MnistData,
    private val models: ModelFactory,
    private val training: NetworkTraining,
    private val report: MnistReport,
) : MnistTask {

    override fun trainAndTest(config: MnistConfig) {
        val split = data.split(config.trainingCount, config.seed)
        val test = data.test()

        println("Een ingelezen beeld, label ${split.training.first().targetId}:")
        report.printImage(split.training.first())
        println("\n$config")
        println("Validatiebeelden: ${split.validation.size}, testbeelden: ${test.size}")

        val model = models.randomNetwork(
            NetworkConfig(MNIST_SIZE * MNIST_SIZE, config.hiddenCount, MNIST_CLASSES),
            config.seed,
        )
        val shuffle = Random(config.seed)

        report.printScore("Epoch 0, validatie", model, split.validation)
        for (epoch in 1..config.epochs) {
            // Iedere epoch een andere volgorde, net als in het dashboard.
            training.train(model, split.training.shuffled(shuffle), 1, config.learningRate, config.batchSize)
            report.printScore("Epoch $epoch, validatie", model, split.validation)
        }

        println()
        report.printScore("Training", model, split.training)
        report.printScore("Test", model, test)
        report.printMistakes(model, test, count = 3)
    }
}
