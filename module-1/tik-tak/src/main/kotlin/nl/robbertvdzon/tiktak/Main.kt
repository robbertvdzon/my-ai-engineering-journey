package nl.robbertvdzon.tiktak

import java.io.File

// De proeven: welk model, welke data, hoe lang trainen en wat printen we.

private const val SEED = 42
private const val EPOCHS = 1000

// Voor de proef in rondes.
private const val FIRST_EPOCHS = 100
private const val EXTRA_EPOCHS = 900

// Het patroon waarvoor een token context niet genoeg is.
private const val DOUBLE_PATTERN = "tik tik tak tak tik tik tak tak tik tik"

fun main() {
    learnAlternatingPattern()
    compareWidthAndContext()
    trainInRounds()
}

// K5 deel 1: leer het afwisselende patroon, sla het model op en gebruik het opnieuw.
private fun learnAlternatingPattern() {
    println("\nK5 deel 1: trainen op tik tak tik")
    val examples = nextTokenExamples(tokenize("tik tak tik"))
    val model = Model.random(ModelConfig(inputCount = 2, embeddingWidth = 2), SEED)

    printAlternatingScore("Voor", model, examples)
    train(model, examples, EPOCHS)
    printAlternatingScore("Na", model, examples)

    val reloaded = saveAndReload(model, File("target/tik-tak-weights.txt"))

    val generated = reloaded.generate(startId = words.indexOf("tik"), count = 6)
    println("Zes nieuwe tokens vanaf tik: $generated")
}

private fun printAlternatingScore(moment: String, model: Model, examples: List<Example>) {
    val tik = words.indexOf("tik")
    val tak = words.indexOf("tak")

    println("$moment de training:")
    println("  Gemiddelde loss: ${model.averageLoss(examples)}")
    println("  Kans op tak na tik: ${model.probabilities(tik)[tak]}")
    println("  Kans op tik na tak: ${model.probabilities(tak)[tik]}")
}

// Na opslaan en herladen moet het model exact dezelfde scores geven.
private fun saveAndReload(model: Model, file: File): Model {
    model.save(file)
    val reloaded = Model.load(file)

    for (inputId in 0 until model.inputCount) {
        check(model.scores(inputId).contentEquals(reloaded.scores(inputId))) {
            "Scores verschillen na herladen"
        }
    }
    println("Scores na herladen zijn gelijk (${file.path}).")
    return reloaded
}

// K5 deel 2: wat helpt meer, een breder model of meer context?
private fun compareWidthAndContext() {
    println("\nK5 deel 2: $DOUBLE_PATTERN")
    val tokens = tokenize(DOUBLE_PATTERN)

    trainAndReport(
        title = "Breed, een token context (E 2x32, W 32x2)",
        config = ModelConfig(inputCount = 2, embeddingWidth = 32),
        examples = secondTokenExamples(tokens),
        inputName = { words[it] },
    )
    trainAndReport(
        title = "Klein, twee tokens context (E 4x2, W 2x2)",
        config = ModelConfig(inputCount = 4, embeddingWidth = 2),
        examples = twoTokenExamples(tokens),
        inputName = ::pairName,
    )
}

private fun trainAndReport(
    title: String,
    config: ModelConfig,
    examples: List<Example>,
    inputName: (Int) -> String,
) {
    val model = Model.random(config, SEED)

    println("\n$title")
    println("  Loss voor training: ${model.averageLoss(examples)}")
    train(model, examples, EPOCHS)
    println("  Loss na training: ${model.averageLoss(examples)}")

    for (inputId in 0 until model.inputCount) {
        val chances = model.probabilities(inputId)
        println(
            "  Na ${inputName(inputId)}: kies ${words[model.predict(inputId)]} " +
                "(kans tik ${"%.3f".format(chances[0])}, tak ${"%.3f".format(chances[1])})"
        )
    }
}

// Begin willekeurig, train, train nog meer, en bekijk na iedere stap de score.
private fun trainInRounds() {
    println("\nTrainen in rondes (klein model, twee tokens context)")
    val examples = twoTokenExamples(tokenize(DOUBLE_PATTERN))
    val model = Model.random(ModelConfig(inputCount = 4, embeddingWidth = 2), SEED)

    printScore("1. Random gewichten", model, examples)

    train(model, examples, FIRST_EPOCHS)
    printScore("2. Na $FIRST_EPOCHS epochs", model, examples)

    // Hetzelfde model traint verder, vanaf waar het was.
    train(model, examples, EXTRA_EPOCHS)
    printScore("3. Na ${FIRST_EPOCHS + EXTRA_EPOCHS} epochs", model, examples)
}

// De loss, het aantal goede antwoorden en de kans op ieder goed antwoord.
private fun printScore(moment: String, model: Model, examples: List<Example>) {
    val correct = examples.count { model.predict(it.inputId) == it.targetId }

    println("\n$moment")
    println("  Loss: ${"%.4f".format(model.averageLoss(examples))}")
    println("  Goed voorspeld: $correct van ${examples.size}")

    for ((inputId, targetId) in examples.distinct().sortedBy { it.inputId }) {
        val chance = model.probabilities(inputId)[targetId] * 100
        println("  ${pairName(inputId)} -> ${words[targetId]}: ${"%.1f".format(chance)}%")
    }
}
