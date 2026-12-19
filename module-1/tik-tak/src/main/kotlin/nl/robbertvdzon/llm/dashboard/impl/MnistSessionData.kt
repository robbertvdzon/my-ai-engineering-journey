package nl.robbertvdzon.llm.dashboard.impl

import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.dashboard.RunSettings
import nl.robbertvdzon.llm.dashboard.SessionData
import nl.robbertvdzon.llm.dashboard.SessionDatasets
import nl.robbertvdzon.llm.mnist.MNIST_CLASSES
import nl.robbertvdzon.llm.mnist.MNIST_SIZE
import nl.robbertvdzon.llm.mnist.MnistConfig
import nl.robbertvdzon.llm.mnist.MnistData

// De MNIST-beelden van 28 x 28. De testset blijft buiten het dashboard.
class MnistSessionData(private val data: MnistData) : SessionData {

    private val config = MnistConfig()

    override val width = MNIST_SIZE
    override val height = MNIST_SIZE
    override val classCount = MNIST_CLASSES
    override val defaultSettings = RunSettings(
        learningRate = config.learningRate,
        batchSize = config.batchSize,
        epochs = config.epochs,
        hiddenCount = config.hiddenCount,
        trainingCount = config.trainingCount,
    )

    override fun datasets(settings: RunSettings): SessionDatasets {
        val split = data.split(settings.trainingCount, config.seed)
        return SessionDatasets(split.training, split.validation)
    }

    // Voorbeelden komen uit de validatiebeelden.
    override fun example(index: Int): VectorExample {
        val validation = data.split(config.trainingCount, config.seed).validation
        return validation[index.mod(validation.size)]
    }
}
