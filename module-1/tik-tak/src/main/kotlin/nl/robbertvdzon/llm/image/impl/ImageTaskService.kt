package nl.robbertvdzon.llm.image.impl

import nl.robbertvdzon.llm.common.NetworkConfig
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.ImageDatasetBuilder
import nl.robbertvdzon.llm.image.ImageReport
import nl.robbertvdzon.llm.image.ImageTask
import nl.robbertvdzon.llm.image.ImageTaskConfig
import nl.robbertvdzon.llm.model.ModelFactory
import kotlin.math.abs

class ImageTaskService(private val models: ModelFactory) : ImageTask {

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
        val model = models.randomNetwork(
            NetworkConfig(config.width * config.height, config.hiddenCount, config.classCount),
            config.modelSeed,
        )

        val example = data.toExample(config.drawings.first { it.label == 7 })
        val prediction = model.forward(example.pixels)

        check(prediction.hidden.size == config.hiddenCount)
        check(prediction.probabilities.size == config.classCount)
        check(abs(prediction.probabilities.sum() - 1.0) < 1e-9) { "Kansen tellen niet op tot 1.0" }

        println("\nForward pass met een ongetraind model")
        println("Gewichten: ${model.weightCount}, biases: ${model.biasCount}")
        report.printPrediction(example.label, prediction, model.loss(prediction, example.label))
    }
}
