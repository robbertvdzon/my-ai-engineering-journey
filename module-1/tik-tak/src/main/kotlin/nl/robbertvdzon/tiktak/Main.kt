package nl.robbertvdzon.tiktak

import nl.robbertvdzon.tiktak.impl.ModelService
import nl.robbertvdzon.tiktak.impl.ReportService
import nl.robbertvdzon.tiktak.impl.TrainingDataService
import nl.robbertvdzon.tiktak.impl.TrainingService

// Hoe lang er in de eerste en de tweede ronde getraind wordt.
private const val FIRST_EPOCHS = 100
private const val EXTRA_EPOCHS = 900

fun main() {
    trainAndReport(tikTakConfig)
}

// Begin willekeurig, train, train nog meer, en bekijk na iedere stap de score.
private fun trainAndReport(config: TextTaskConfig) {
    // Hier kies je welke implementaties gebruikt worden.
    val data: TrainingData = TrainingDataService(config.words, config.rows)
    val training: Training = TrainingService()
    val report: Report = ReportService(data)
    val model: TrainableModel = ModelService.random(
        ModelConfig(data.inputCount, config.embeddingWidth, outputCount = data.words.size),
        config.seed,
    )

    println(config.title)
    report.printScore("1. Random gewichten", model, data.examples)

    training.train(model, data.examples, FIRST_EPOCHS)
    report.printScore("2. Na ${FIRST_EPOCHS} epochs", model, data.examples)

    // Hetzelfde model traint verder, vanaf waar het was.
    training.train(model, data.examples, EXTRA_EPOCHS)
    report.printScore("3. Na ${FIRST_EPOCHS + EXTRA_EPOCHS} epochs", model, data.examples)
}
