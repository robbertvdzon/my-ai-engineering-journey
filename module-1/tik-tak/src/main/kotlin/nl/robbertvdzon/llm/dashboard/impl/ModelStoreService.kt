package nl.robbertvdzon.llm.dashboard.impl

import nl.robbertvdzon.llm.common.Matrix
import nl.robbertvdzon.llm.dashboard.ModelStore
import nl.robbertvdzon.llm.dashboard.RunSettings
import nl.robbertvdzon.llm.dashboard.SavedModel
import nl.robbertvdzon.llm.dashboard.SessionData
import nl.robbertvdzon.llm.model.ModelFactory
import java.io.File
import java.util.Properties

private const val PIXEL_ORDER = "rij voor rij, van links naar rechts"

// Bewaart een model als leesbaar tekstbestand met regels sleutel=waarde.
class ModelStoreService(
    private val file: File,
    private val data: SessionData,
    private val models: ModelFactory,
) : ModelStore {

    override val location: String = file.path

    override fun save(saved: SavedModel) {
        val model = saved.model
        val settings = saved.settings
        val properties = Properties()

        // Afspraken over de invoer en de antwoorden.
        properties["pixelOrder"] = PIXEL_ORDER
        properties["width"] = data.width.toString()
        properties["height"] = data.height.toString()
        properties["labels"] = labels()

        properties["layers"] = "${model.hiddenWeights.size},${model.hiddenBiases.size},${model.outputBiases.size}"
        properties["hiddenWeights"] = text(model.hiddenWeights)
        properties["hiddenBiases"] = text(model.hiddenBiases)
        properties["outputWeights"] = text(model.outputWeights)
        properties["outputBiases"] = text(model.outputBiases)

        properties["learningRate"] = settings.learningRate.toString()
        properties["batchSize"] = settings.batchSize.toString()
        properties["epochs"] = settings.epochs.toString()
        properties["hiddenCount"] = settings.hiddenCount.toString()
        properties["variantsPerDrawing"] = settings.variantsPerDrawing.toString()
        properties["maxChangedPixels"] = settings.maxChangedPixels.toString()
        properties["trainingCount"] = settings.trainingCount.toString()
        properties["completedEpochs"] = saved.epoch.toString()
        properties["checkProbabilities"] = text(saved.checkProbabilities)

        file.absoluteFile.parentFile.mkdirs()
        file.writer().use { properties.store(it, "Cijfermodel") }
    }

    override fun load(): SavedModel {
        require(file.exists()) { "Er is nog geen opgeslagen model" }
        val properties = Properties()
        file.reader().use { properties.load(it) }

        fun value(key: String) = requireNotNull(properties.getProperty(key)) { "$key ontbreekt in $location" }
        fun int(key: String) = value(key).toInt()
        fun vector(key: String) = vectorOf(value(key))
        fun matrix(key: String): Matrix = value(key).split(";").map(::vectorOf).toTypedArray()

        // Een model met een andere pixelvolgorde zou zonder foutmelding verkeerd voorspellen.
        require(value("pixelOrder") == PIXEL_ORDER) { "Andere pixelvolgorde" }
        require(int("width") == data.width && int("height") == data.height) { "Andere rastergrootte" }
        require(value("labels") == labels()) { "Andere labels" }

        return SavedModel(
            model = models.network(
                matrix("hiddenWeights"),
                vector("hiddenBiases"),
                matrix("outputWeights"),
                vector("outputBiases"),
            ),
            settings = RunSettings(
                learningRate = value("learningRate").toDouble(),
                batchSize = int("batchSize"),
                epochs = int("epochs"),
                hiddenCount = int("hiddenCount"),
                variantsPerDrawing = int("variantsPerDrawing"),
                maxChangedPixels = int("maxChangedPixels"),
                // Ontbreekt in modellen die voor de MNIST-modus zijn opgeslagen.
                trainingCount = properties.getProperty("trainingCount", "5000").toInt(),
            ),
            epoch = int("completedEpochs"),
            checkProbabilities = vector("checkProbabilities"),
        )
    }

    private fun labels() = (0 until data.classCount).joinToString(",")

    private fun text(values: DoubleArray) = values.joinToString(",")

    private fun text(matrix: Matrix) = matrix.joinToString(";") { text(it) }

    private fun vectorOf(text: String) = text.split(",").map(String::toDouble).toDoubleArray()
}
