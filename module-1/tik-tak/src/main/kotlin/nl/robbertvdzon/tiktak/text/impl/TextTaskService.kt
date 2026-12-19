package nl.robbertvdzon.tiktak.text.impl

import nl.robbertvdzon.tiktak.model.ModelConfig
import nl.robbertvdzon.tiktak.model.ModelFactory
import nl.robbertvdzon.tiktak.model.TrainableModel
import nl.robbertvdzon.tiktak.text.Report
import nl.robbertvdzon.tiktak.text.TextTask
import nl.robbertvdzon.tiktak.text.TextTaskConfig
import nl.robbertvdzon.tiktak.text.TrainingData
import nl.robbertvdzon.tiktak.training.Training

// Hoe lang er in de eerste en de tweede ronde getraind wordt.
private const val FIRST_EPOCHS = 100
private const val EXTRA_EPOCHS = 900

class TextTaskService(
    private val models: ModelFactory,
    private val training: Training,
) : TextTask {

    // Begin willekeurig, train, train nog meer, en bekijk na iedere stap de score.
    override fun trainAndReport(config: TextTaskConfig) {
        val data: TrainingData = TrainingDataService(config.words, config.rows)
        val report: Report = ReportService(data)
        val model: TrainableModel = models.random(
            ModelConfig(data.inputCount, config.embeddingWidth, outputCount = data.words.size),
            config.seed,
        )

        println(config.title)
        report.printScore("1. Random gewichten", model, data.examples)

        training.train(model, data.examples, FIRST_EPOCHS)
        report.printScore("2. Na $FIRST_EPOCHS epochs", model, data.examples)

        // Hetzelfde model traint verder, vanaf waar het was.
        training.train(model, data.examples, EXTRA_EPOCHS)
        report.printScore("3. Na ${FIRST_EPOCHS + EXTRA_EPOCHS} epochs", model, data.examples)
    }
}
