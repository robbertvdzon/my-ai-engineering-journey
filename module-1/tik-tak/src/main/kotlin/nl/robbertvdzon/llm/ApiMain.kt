package nl.robbertvdzon.llm

import nl.robbertvdzon.llm.api.ApiServer
import nl.robbertvdzon.llm.api.impl.ApiServerService
import nl.robbertvdzon.llm.dashboard.ModelStore
import nl.robbertvdzon.llm.dashboard.impl.ModelStoreService
import nl.robbertvdzon.llm.dashboard.impl.SmallSessionData
import nl.robbertvdzon.llm.image.Drawing
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.digitConfig
import nl.robbertvdzon.llm.image.impl.ImageDataService
import nl.robbertvdzon.llm.image.impl.ImageDatasetService
import nl.robbertvdzon.llm.image.impl.VariantGeneratorService
import nl.robbertvdzon.llm.inference.Predictor
import nl.robbertvdzon.llm.inference.impl.PredictorService
import nl.robbertvdzon.llm.messages.ChatModel
import nl.robbertvdzon.llm.messages.impl.DigitChatModel
import nl.robbertvdzon.llm.messages.impl.KnownWordsFilter
import nl.robbertvdzon.llm.messages.impl.TikTakChatModel
import nl.robbertvdzon.llm.model.impl.ModelFactoryService
import nl.robbertvdzon.llm.tiktak.tikTakConfig
import nl.robbertvdzon.llm.tokenizer.impl.TokenizerService
import nl.robbertvdzon.llm.transformer.impl.CheckpointStoreService
import nl.robbertvdzon.llm.transformer.impl.TransformerFactoryService
import java.io.File
import java.security.MessageDigest

private const val TIKTAK_MODEL = "tiktak"
private const val DIGIT_MODEL = "digit-recognizer"
private const val DEFAULT_PORT = 8766
private const val TIKTAK_CHECKPOINT = "saved-models/transformer.properties"
private const val DIGIT_CHECKPOINT = "saved-models/cijfermodel.properties"

// Laadt beide modellen een keer en start de REST-API.
// Eerst maken: TransformerMain voor Tik-Tak, en opslaan in het dashboard voor de cijfers.
fun main() {
    val predictor = loadTikTak()
    val tikTak: ChatModel =
        TikTakChatModel(TIKTAK_MODEL, KnownWordsFilter(tikTakConfig.words.toSet()), predictor)

    val server: ApiServer = ApiServerService(
        predictors = mapOf(TIKTAK_MODEL to predictor),
        chatModels = listOf(tikTak, loadDigitModel()),
    )
    // Een andere poort kan met de omgevingsvariabele PORT.
    server.start(System.getenv("PORT")?.toInt() ?: DEFAULT_PORT)
    // De webserver draait in een eigen thread; houd het programma in leven.
    Thread.currentThread().join()
}

private fun loadTikTak(): Predictor {
    val file = File(TIKTAK_CHECKPOINT)
    val checkpoint = CheckpointStoreService(file, TransformerFactoryService()).load()
    println("$TIKTAK_MODEL: ${file.path}, dataset ${checkpoint.datasetVersion}, sha256 ${hash(file)}")
    val predictor = PredictorService(TokenizerService(checkpoint.vocabulary), checkpoint.model)

    // Directe aanroepen, zonder HTTP, om de antwoorden van de routes mee te vergelijken.
    listOf("tik tak tik", "tik tak", "tak tak tik tik").forEach {
        println("  direct '$it' -> ${predictor.predictNextToken(it).nextToken}")
    }
    return predictor
}

private fun loadDigitModel(): ChatModel {
    val file = File(DIGIT_CHECKPOINT)
    val imageData: ImageData = ImageDataService(digitConfig.width, digitConfig.height)
    val datasets = ImageDatasetService(imageData, VariantGeneratorService())
    val store: ModelStore =
        ModelStoreService(file, SmallSessionData(digitConfig, imageData, datasets), ModelFactoryService())
    val saved = store.load()
    println("$DIGIT_MODEL: ${file.path}, ${saved.epoch} epochs, sha256 ${hash(file)}")

    // Direct op de 35 pixelwaarden, zonder de Messages-route.
    fun direct(drawing: Drawing) {
        val digit = saved.model.forward(imageData.toExample(drawing).inputs).predictedId
        println("  direct doelcijfer ${drawing.label} (${drawing.rows.joinToString("/")}) -> $digit")
    }
    direct(digitConfig.drawings.first())
    direct(digitConfig.validationDrawings.first { it.label == 4 })

    return DigitChatModel(DIGIT_MODEL, digitConfig.width, digitConfig.height, imageData, saved.model)
}

// Het begin van de SHA-256, om te zien welk bestand geladen is.
private fun hash(file: File): String =
    MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }.take(12)
