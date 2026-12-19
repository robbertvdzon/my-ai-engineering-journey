package nl.robbertvdzon.llm.image.impl

import kotlin.math.abs
import nl.robbertvdzon.llm.common.NetworkConfig
import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.ImageDatasetBuilder
import nl.robbertvdzon.llm.image.ImageReport
import nl.robbertvdzon.llm.image.ImageTask
import nl.robbertvdzon.llm.image.ImageTaskConfig
import nl.robbertvdzon.llm.image.Score
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.model.TrainableNetwork
import nl.robbertvdzon.llm.training.NetworkTraining
import nl.robbertvdzon.llm.training.SlopeCheck

// Hoe lang en hoe snel het cijfermodel traint.
private const val EPOCHS = 200
private const val LEARNING_RATE = 0.1

// C5: de twee versies die vergeleken worden, met na hoeveel epochs gemeten wordt.
private val CANDIDATE_RATES = listOf("A" to 0.03, "B" to 0.10)
private const val MEASURE_EVERY = 100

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
        training.train(model, examples, EPOCHS, LEARNING_RATE)
        report.printScore("Na $EPOCHS epochs", model, examples)
    }

    override fun compareLearningRates(config: ImageTaskConfig) {
        val data: ImageData = ImageDataService(config.width, config.height)
        val report: ImageReport = ImageReportService(data)
        val dataset = ImageDatasetService(data, VariantGeneratorService()).build(config)
        val trainingSet = dataset.training.map { data.toExample(it) }
        val validationSet = dataset.validation.map { data.toExample(it) }

        println("\nTwee leertempo's vergelijken op ${trainingSet.size} trainingsbeelden")

        val candidates = CANDIDATE_RATES.map { (name, learningRate) ->
            // Dezelfde seed, dus beide beginnen met dezelfde gewichten.
            val model = newModel(config)
            println("\nModel $name, leertempo $learningRate")

            var score = printScores(report, 0, model, trainingSet, validationSet)
            for (epoch in MEASURE_EVERY..EPOCHS step MEASURE_EVERY) {
                training.train(model, trainingSet, MEASURE_EVERY, learningRate)
                score = printScores(report, epoch, model, trainingSet, validationSet)
            }
            Triple(name, model, score)
        }

        // Keuzeregel: de meeste juiste validatievoorspellingen, daarna de laagste validatieloss.
        val (name, model, _) = candidates.minWith(
            compareByDescending<Triple<String, TrainableNetwork, Score>> { it.third.correct }
                .thenBy { it.third.loss }
        )

        println("\nModel $name per validatiebeeld:")
        report.printResults(model, validationSet)

        // Pas na de keuze, en alleen voor de gekozen versie.
        val testSet = dataset.test.map { data.toExample(it) }
        println("\nGekozen op validatie: model $name. Nu de test:")
        report.printResults(model, testSet)
        report.printScore("Test", model, testSet)
    }

    // Print training en validatie, en geeft de validatiescore terug.
    private fun printScores(
        report: ImageReport,
        epoch: Int,
        model: TrainableNetwork,
        trainingSet: List<VectorExample>,
        validationSet: List<VectorExample>,
    ): Score {
        report.printScore("  epoch $epoch, training ", model, trainingSet)
        return report.printScore("  epoch $epoch, validatie", model, validationSet)
    }

    private fun newModel(config: ImageTaskConfig): TrainableNetwork =
        models.randomNetwork(
            NetworkConfig(config.width * config.height, config.hiddenCount, config.classCount),
            config.modelSeed,
        )
}
