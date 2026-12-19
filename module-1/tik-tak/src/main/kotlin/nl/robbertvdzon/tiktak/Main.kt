package nl.robbertvdzon.tiktak

// De proef: begin willekeurig, train, train nog meer, en bekijk na iedere stap de score.

private const val SEED = 42
private const val FIRST_EPOCHS = 100
private const val EXTRA_EPOCHS = 900

// Het patroon dat het model moet leren.
private const val PATTERN = "tik tik tak tak tik tik tak tak tik tik"

fun main() {
    println("Trainen in rondes (klein model, twee tokens context)")
    val examples = twoTokenExamples(tokenize(PATTERN))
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
