package nl.robbertvdzon.llm.tokenizer.impl

import nl.robbertvdzon.llm.common.ModelConfig
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.tokenizer.ReferenceModel
import nl.robbertvdzon.llm.tokenizer.END_TOKEN
import nl.robbertvdzon.llm.tokenizer.TokenModel
import nl.robbertvdzon.llm.tokenizer.TokenModelStore
import nl.robbertvdzon.llm.tokenizer.Tokenizer
import nl.robbertvdzon.llm.tokenizer.TokenizerConfig
import nl.robbertvdzon.llm.tokenizer.TokenizerTask
import nl.robbertvdzon.llm.tokenizer.WindowBuilder
import nl.robbertvdzon.llm.training.Training

private const val EPOCHS = 1000

class TokenizerTaskService(
    private val windowBuilder: WindowBuilder,
    private val models: ModelFactory,
    private val training: Training,
    private val store: TokenModelStore,
    private val reference: ReferenceModel,
) : TokenizerTask {

    override fun run(config: TokenizerConfig) {
        val tokenizer: Tokenizer = TokenizerService(config.vocabulary)

        showTokens(tokenizer, config.exampleTexts)
        // Eerst zijn de reeksen verdeeld (in de configuratie), pas daarna komen de vensters.
        showWindows("Training", tokenizer, config.trainingTexts, config.contextLength)
        showWindows("Validatie", tokenizer, config.validationTexts, config.contextLength)
        checkReload(tokenizer, config)
    }

    private fun showTokens(tokenizer: Tokenizer, texts: List<String>) {
        println("Woordenschat: " + tokenizer.vocabulary.withIndex().joinToString { "${it.value}=${it.index}" })
        texts.forEach { println("$it -> ${tokenizer.encode(it)}") }
    }

    private fun showWindows(name: String, tokenizer: Tokenizer, texts: List<String>, contextLength: Int) {
        println("\n$name")
        texts.forEach { text ->
            val tokenIds = tokenizer.encode(text)
            val windows = windowBuilder.windows(tokenIds, contextLength)

            println("$text -> $tokenIds")
            windows.forEach { println("  invoer ${it.inputIds}  doel ${it.targetIds}") }
            check(windows.last().targetIds.last() == tokenizer.vocabulary.indexOf(END_TOKEN)) {
                "Het laatste doel moet <eos> zijn"
            }
        }
    }

    private fun checkReload(tokenizer: Tokenizer, config: TokenizerConfig) {
        val data = reference.data
        val modelConfig = ModelConfig(data.inputCount, reference.embeddingWidth, data.words.size)
        val model = models.random(modelConfig, reference.seed)
        training.train(model, data.examples, EPOCHS)

        store.save(TokenModel(tokenizer.vocabulary, config.contextLength, modelConfig, model))
        val loaded = store.load()
        val loadedTokenizer: Tokenizer = TokenizerService(loaded.vocabulary)

        println("\nOpgeslagen en herladen: ${store.location}")
        println("Woordenschat gelijk: ${loaded.vocabulary == tokenizer.vocabulary}")
        println("Contextlengte: ${loaded.contextLength}, ${loaded.config}")

        config.exampleTexts.forEach { text ->
            val before = tokenizer.encode(text)
            val after = loadedTokenizer.encode(text)
            println("ID's van '$text': voor $before, na $after, gelijk: ${before == after}")
        }

        for (inputId in 0 until data.inputCount) {
            val before = model.scores(inputId)
            val after = loaded.model.scores(inputId)
            println(
                "Scores '${data.inputName(inputId)}': voor ${format(before)}, na ${format(after)}, " +
                    "gelijk: ${before.contentEquals(after)}"
            )
        }

        val correct = data.examples.count { loaded.model.predict(it.inputId) == it.targetId }
        println("Herladen model: $correct van ${data.examples.size} goed")
    }

    private fun format(scores: DoubleArray): String = scores.joinToString(prefix = "[", postfix = "]") { "%.4f".format(it) }
}
