package nl.robbertvdzon.llm.tokenizer.impl

import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.common.ModelConfig
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.tokenizer.TokenModel
import nl.robbertvdzon.llm.tokenizer.TokenModelStore
import java.io.File
import java.util.Properties

// Bewaart woordenschat, contextlengte, configuratie en gewichten samen in een tekstbestand.
class TokenModelStoreService(
    private val file: File,
    private val models: ModelFactory,
) : TokenModelStore {

    override val location: String get() = file.path

    override fun save(tokenModel: TokenModel) {
        val properties = Properties()
        // Tokens bevatten geen spaties, dus een spatie kan ze scheiden.
        properties["vocabulary"] = tokenModel.vocabulary.joinToString(" ")
        properties["contextLength"] = tokenModel.contextLength.toString()
        properties["inputCount"] = tokenModel.config.inputCount.toString()
        properties["embeddingWidth"] = tokenModel.config.embeddingWidth.toString()
        properties["outputCount"] = tokenModel.config.outputCount.toString()
        properties["embedding"] = write(tokenModel.model.embedding)
        properties["output"] = write(tokenModel.model.output)

        file.absoluteFile.parentFile.mkdirs()
        file.outputStream().use { properties.store(it, "Tik-Tak model") }
    }

    override fun load(): TokenModel {
        require(file.exists()) { "Geen opgeslagen model: ${file.path}" }
        val properties = Properties().apply { file.inputStream().use { load(it) } }
        fun text(key: String) = requireNotNull(properties.getProperty(key)) { "Het bestand mist $key" }
        fun int(key: String) = text(key).toInt()

        val config = ModelConfig(int("inputCount"), int("embeddingWidth"), int("outputCount"))
        val embedding = read(text("embedding"), config.inputCount, config.embeddingWidth)
        val output = read(text("output"), config.embeddingWidth, config.outputCount)

        return TokenModel(
            vocabulary = text("vocabulary").split(" "),
            contextLength = int("contextLength"),
            config = config,
            model = models.model(embedding, output),
        )
    }

    // Alle getallen van een matrix, rij voor rij.
    private fun write(matrix: Matrix): String = matrix.joinToString(",") { it.joinToString(",") }

    private fun read(text: String, rows: Int, columns: Int): Matrix {
        val values = text.split(",").map { it.toDouble() }
        require(values.size == rows * columns) { "Verwacht ${rows * columns} gewichten, niet ${values.size}" }
        return Array(rows) { row -> DoubleArray(columns) { column -> values[row * columns + column] } }
    }
}
