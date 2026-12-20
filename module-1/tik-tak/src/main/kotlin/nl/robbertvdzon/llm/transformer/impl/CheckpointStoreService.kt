package nl.robbertvdzon.llm.transformer.impl

import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.transformer.Checkpoint
import nl.robbertvdzon.llm.transformer.CheckpointStore
import nl.robbertvdzon.llm.transformer.TransformerConfig
import nl.robbertvdzon.llm.transformer.TransformerFactory
import java.io.File
import java.util.Properties

private const val WEIGHT_PREFIX = "weight."

class CheckpointStoreService(
    private val file: File,
    private val models: TransformerFactory,
) : CheckpointStore {

    override val location: String get() = file.path

    override fun save(checkpoint: Checkpoint) {
        val config = checkpoint.model.config
        val properties = Properties()
        properties["vocabulary"] = checkpoint.vocabulary.joinToString(" ")
        properties["datasetVersion"] = checkpoint.datasetVersion
        properties["vocabularySize"] = config.vocabularySize.toString()
        properties["width"] = config.width.toString()
        properties["hiddenWidth"] = config.hiddenWidth.toString()
        properties["contextLimit"] = config.contextLimit.toString()
        properties["seed"] = config.seed.toString()
        // Iedere matrix als "rijen kolommen getallen...".
        checkpoint.model.weights.forEach { (name, weight) ->
            val values = weight.joinToString(" ") { it.joinToString(" ") }
            properties[WEIGHT_PREFIX + name] = "${weight.size} ${weight[0].size} $values"
        }

        file.absoluteFile.parentFile.mkdirs()
        file.outputStream().use { properties.store(it, "Tik-Tak-transformer") }
    }

    override fun load(): Checkpoint {
        require(file.exists()) { "Geen checkpoint: ${file.path}" }
        val properties = Properties().apply { file.inputStream().use { load(it) } }
        fun text(key: String) = requireNotNull(properties.getProperty(key)) { "Het checkpoint mist $key" }
        fun int(key: String) = text(key).toInt()

        val config = TransformerConfig(
            int("vocabularySize"), int("width"), int("hiddenWidth"), int("contextLimit"), int("seed"),
        )
        val weights = properties.stringPropertyNames()
            .filter { it.startsWith(WEIGHT_PREFIX) }
            .associate { it.removePrefix(WEIGHT_PREFIX) to read(text(it)) }

        return Checkpoint(text("vocabulary").split(" "), text("datasetVersion"), models.create(config, weights))
    }

    private fun read(text: String): Matrix {
        val parts = text.split(" ")
        val rows = parts[0].toInt()
        val columns = parts[1].toInt()
        require(parts.size == 2 + rows * columns) { "Onvolledige matrix in het checkpoint" }
        return Array(rows) { i -> DoubleArray(columns) { j -> parts[2 + i * columns + j].toDouble() } }
    }
}
