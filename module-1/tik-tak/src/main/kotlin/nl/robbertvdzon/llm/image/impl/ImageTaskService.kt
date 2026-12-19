package nl.robbertvdzon.llm.image.impl

import kotlin.math.abs
import nl.robbertvdzon.llm.common.NetworkConfig
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.ImageDatasetBuilder
import nl.robbertvdzon.llm.image.ImageReport
import nl.robbertvdzon.llm.image.ImageTask
import nl.robbertvdzon.llm.image.ImageTaskConfig
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.model.TrainableNetwork
import nl.robbertvdzon.llm.training.NetworkTraining
import nl.robbertvdzon.llm.training.SlopeCheck

// Hoe lang het cijfermodel traint.
private const val EPOCHS = 200

class ImageTaskService(
    private val models: ModelFactory,
    private val training: NetworkTraining,
    private val slopeCheck: SlopeCheck,
) : ImageTask {

    override fun checkDrawings(config: ImageTaskConfig) {
        val data: ImageData = ImageDataService(config.width, config.height)
        val report: ImageReport = ImageReportService(data)

        println("\n${config.title}")
        report.printRoundTrip(config.drawings, exampleLabel = 7)
    }

    override fun prepareDataset(config: ImageTaskConfig) {
        val data: ImageData = ImageDataService(config.width, config.height)
        val builder: ImageDatasetBuilder = ImageDatasetService(data, VariantGeneratorService())
        val report: ImageReport = ImageReportService(data)

        println("\nDataset")
        report.printDataset(builder.build(config), exampleLabels = listOf(1, 7, 8))
    }

    override fun forwardPass(config: ImageTaskConfig) {
        val data: ImageData = ImageDataService(config.width, config.height)
        val report: ImageReport = ImageReportService(data)
        val model = newModel(config)

        val example = data.toExample(config.drawings.first { it.label == 7 })
        val prediction = model.forward(example.inputs)

        check(prediction.hidden.size == config.hiddenCount)
        check(prediction.probabilities.size == config.classCount)
        check(abs(prediction.probabilities.sum() - 1.0) < 1e-9) { "Kansen tellen niet op tot 1.0" }

        println("\nForward pass met een ongetraind model")
        println("Gewichten: ${model.weightCount}, biases: ${model.biasCount}")
        report.printPrediction(example.targetId, prediction, model.loss(prediction, example.targetId))
    }

    override fun learn(config: ImageTaskConfig) {
        val data: ImageData = ImageDataService(config.width, config.height)
        val report: ImageReport = ImageReportService(data)
        val model = newModel(config)
        // Alleen de originele tekeningen: validatie en test komen later.
        val examples = config.drawings.map { data.toExample(it) }

        println("\nHellingen controleren op een tekening van een 7")
        report.printSlopeComparisons(slopeCheck.compare(model, examples.first { it.targetId == 7 }))

        println("\nTrainen op ${examples.size} tekeningen")
        report.printScore("Voor de training", model, examples)
        training.train(model, examples, EPOCHS)
        report.printScore("Na $EPOCHS epochs", model, examples)
    }

    private fun newModel(config: ImageTaskConfig): TrainableNetwork =
        models.randomNetwork(
            NetworkConfig(config.width * config.height, config.hiddenCount, config.classCount),
            config.modelSeed,
        )
}
