package nl.robbertvdzon.llm.transformer.impl

import nl.robbertvdzon.llm.common.Example
import nl.robbertvdzon.llm.common.ModelConfig
import nl.robbertvdzon.llm.model.Model
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.tokenizer.ContextWindow
import nl.robbertvdzon.llm.tokenizer.Tokenizer
import nl.robbertvdzon.llm.tokenizer.WindowBuilder
import nl.robbertvdzon.llm.training.Training
import nl.robbertvdzon.llm.transformer.Checkpoint
import nl.robbertvdzon.llm.transformer.CheckpointStore
import nl.robbertvdzon.llm.transformer.Transformer
import nl.robbertvdzon.llm.transformer.TransformerFactory
import nl.robbertvdzon.llm.transformer.TransformerTask
import nl.robbertvdzon.llm.transformer.TransformerTaskConfig
import nl.robbertvdzon.llm.transformer.TransformerTraining
import kotlin.math.abs
import kotlin.math.ln

private const val ONE_TOKEN_EPOCHS = 500

// Een doel in een venster; "vast" als het patroon het antwoord al bepaalt.
private class Target(val inputIds: List<Int>, val targetId: Int, val determined: Boolean)

class TransformerTaskService(
    private val tokenizer: Tokenizer,
    private val windowBuilder: WindowBuilder,
    private val transformers: TransformerFactory,
    private val training: TransformerTraining,
    private val models: ModelFactory,
    private val oneTokenTraining: Training,
    private val store: CheckpointStore,
) : TransformerTask {

    override fun run(config: TransformerTaskConfig) {
        require(tokenizer.vocabulary == config.vocabulary) { "De tokenizer heeft een andere woordenschat" }
        val trainingWindows = windows(config, config.trainingLengths)
        val validationWindows = windows(config, config.validationLengths)
        val model = transformers.random(config.model)

        println("${model.weights.values.sumOf { it.size * it[0].size }} parameters, ${config.model}")
        println("Vensters: ${trainingWindows.size} training, ${validationWindows.size} validatie")
        checkShapeAndMask(model)
        checkSlopes(model, trainingWindows.take(2))

        println("\nVoor training")
        printLoss(model, trainingWindows, validationWindows)
        training.train(model, trainingWindows, config.steps, config.learningRate)
        println("Na ${config.steps} stappen")
        printLoss(model, trainingWindows, validationWindows)

        val oneToken = trainOneToken(config, trainingWindows)
        println("\nEen token context (K5), zelfde doelen")
        printOneTokenLoss(oneToken, "Training", trainingWindows)
        printOneTokenLoss(oneToken, "Validatie", validationWindows)

        printPredictions(config, model, oneToken, listOf("tak tak tik tik", "tik tak tak tik", "tik tik"))
        checkReload(config, model, "tak tik tik")
    }

    // Reeksen die het patroon op alle vier de plekken beginnen, daarna pas de vensters.
    private fun windows(config: TransformerTaskConfig, lengths: List<Int>): List<ContextWindow> =
        lengths.flatMap { length ->
            config.pattern.indices.flatMap { start ->
                val text = List(length) { config.pattern[(start + it) % config.pattern.size] }.joinToString(" ")
                windowBuilder.windows(tokenizer.encode(text), config.model.contextLimit)
            }
        }

    // De invoer is de reeks zonder <eos>.
    private fun inputIds(text: String) = tokenizer.encode(text).dropLast(1)

    private fun checkShapeAndMask(model: Transformer) {
        val first = model.scores(inputIds("tik tak tik"))
        val second = model.scores(inputIds("tik tak tak"))

        println("\nMaskertest met willekeurige gewichten")
        println("Vorm: ${first.size} posities x ${first[0].size} scores")
        first.indices.forEach { position ->
            val difference = first[position].indices.maxOf { abs(first[position][it] - second[position][it]) }
            println("  positie $position: grootste verschil $difference")
        }
        // Posities 0, 1 en 2 zijn <bos> en de eerste twee woorden; alleen positie 3 is veranderd.
        check((0..2).all { first[it].contentEquals(second[it]) }) { "Het masker lekt" }
        check(!first[3].contentEquals(second[3])) { "De laatste positie reageert niet op haar token" }
    }

    // Vergelijkt een paar teruggerekende hellingen van iedere matrix met numerieke hellingen.
    private fun checkSlopes(model: Transformer, windows: List<ContextWindow>) {
        val slopes = model.lossAndSlopes(windows).slopes
        val h = 1e-5
        var largest = 0.0
        model.weights.forEach { (name, weight) ->
            for (i in 0 until minOf(3, weight.size)) for (j in 0 until minOf(3, weight[i].size)) {
                val original = weight[i][j]
                weight[i][j] = original + h
                val higher = model.lossAndSlopes(windows).loss
                weight[i][j] = original - h
                val lower = model.lossAndSlopes(windows).loss
                weight[i][j] = original
                largest = maxOf(largest, abs((higher - lower) / (2 * h) - slopes.getValue(name)[i][j]))
            }
        }
        println("Hellingcontrole, grootste verschil met numeriek: $largest")
        check(largest < 1e-6) { "De teruggerekende hellingen kloppen niet" }
    }

    // Alle doelen, met erbij of het patroon het antwoord bepaalt: na twee woorden, en het doel is geen <eos>.
    private fun targets(windows: List<ContextWindow>): List<Target> {
        val wordIds = setOf(tokenizer.vocabulary.indexOf("tik"), tokenizer.vocabulary.indexOf("tak"))
        return windows.flatMap { window ->
            window.targetIds.indices.map { position ->
                val input = window.inputIds.take(position + 1)
                val targetId = window.targetIds[position]
                Target(input, targetId, input.count { it in wordIds } >= 2 && targetId in wordIds)
            }
        }
    }

    private fun report(name: String, targets: List<Target>, probability: (Target) -> Double) {
        val all = targets.map { -ln(probability(it)) }.average()
        val determined = targets.filter { it.determined }.map { -ln(probability(it)) }.average()
        println("  $name: alle doelen %.4f, vaste doelen %.4f".format(all, determined))
    }

    private fun printLoss(model: Transformer, training: List<ContextWindow>, validation: List<ContextWindow>) {
        fun probability(target: Target) = softmax(model.scores(target.inputIds).last())[target.targetId]
        report("Training", targets(training), ::probability)
        report("Validatie", targets(validation), ::probability)
    }

    // Het K5-model: alleen het laatste token als invoer.
    private fun trainOneToken(config: TransformerTaskConfig, windows: List<ContextWindow>): Model {
        val size = config.vocabulary.size
        val model = models.random(ModelConfig(size, config.model.width, size), config.model.seed)
        val examples = targets(windows).map { Example(it.inputIds.last(), it.targetId) }
        oneTokenTraining.train(model, examples, ONE_TOKEN_EPOCHS)
        return model
    }

    private fun printOneTokenLoss(model: Model, name: String, windows: List<ContextWindow>) =
        report(name, targets(windows)) { model.probabilities(it.inputIds.last())[it.targetId] }

    private fun printPredictions(config: TransformerTaskConfig, model: Transformer, oneToken: Model, texts: List<String>) {
        println("\nVoorspellingen met hetzelfde laatste token")
        texts.forEach { text ->
            val ids = inputIds(text)
            println("  $text")
            println("    transformer: " + describe(config, softmax(model.scores(ids).last())))
            println("    een token:   " + describe(config, oneToken.probabilities(ids.last())))
        }
    }

    private fun describe(config: TransformerTaskConfig, probabilities: DoubleArray): String =
        config.vocabulary.indices
            .sortedByDescending { probabilities[it] }
            .take(2)
            .joinToString { "${config.vocabulary[it]} %.1f%%".format(probabilities[it] * 100) }

    private fun checkReload(config: TransformerTaskConfig, model: Transformer, text: String) {
        store.save(Checkpoint(tokenizer.vocabulary, config.datasetVersion, model))
        val loaded = store.load()

        val before = model.scores(inputIds(text))
        val after = loaded.model.scores(inputIds(text))
        val same = before.indices.all { before[it].contentEquals(after[it]) }

        println("\nCheckpoint: ${store.location}, dataset ${loaded.datasetVersion}, seed ${loaded.model.config.seed}")
        println("Woordenschat gelijk: ${loaded.vocabulary == tokenizer.vocabulary}")
        println("Scores van '$text' voor en na herladen gelijk: $same")
    }
}
