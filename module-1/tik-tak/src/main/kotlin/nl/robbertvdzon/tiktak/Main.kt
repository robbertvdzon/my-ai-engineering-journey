package nl.robbertvdzon.tiktak

import nl.robbertvdzon.tiktak.impl.ModelService
import nl.robbertvdzon.tiktak.impl.ReportService
import nl.robbertvdzon.tiktak.impl.TrainingDataService
import nl.robbertvdzon.tiktak.impl.TrainingService

// De proef: begin willekeurig, train, train nog meer, en bekijk na iedere stap de score.

private const val SEED = 42
private const val FIRST_EPOCHS = 100
private const val EXTRA_EPOCHS = 900
private const val EMBEDDING_WIDTH = 2

// Het patroon dat het model moet leren.
private const val PATTERN = "tik tik tak tak tik tik tak tak tik tik"

// Hier kies je welke implementaties gebruikt worden.
fun main() {
    val data: TrainingData = TrainingDataService()
    val training: Training = TrainingService()
    val report: Report = ReportService(data)
    val model: TrainableModel = ModelService.random(
        ModelConfig(data.inputCount, EMBEDDING_WIDTH, outputCount = data.words.size),
        SEED,
    )

    val examples = data.examples(PATTERN)

    println("Trainen in rondes (klein model, twee tokens context)")
    report.printScore("1. Random gewichten", model, examples)

    training.train(model, examples, FIRST_EPOCHS)
    report.printScore("2. Na $FIRST_EPOCHS epochs", model, examples)

    // Hetzelfde model traint verder, vanaf waar het was.
    training.train(model, examples, EXTRA_EPOCHS)
    report.printScore("3. Na ${FIRST_EPOCHS + EXTRA_EPOCHS} epochs", model, examples)
}
