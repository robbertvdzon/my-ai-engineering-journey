package nl.robbertvdzon.llm

import nl.robbertvdzon.llm.dashboard.DashboardServer
import nl.robbertvdzon.llm.dashboard.SessionData
import nl.robbertvdzon.llm.dashboard.TrainingSession
import nl.robbertvdzon.llm.dashboard.impl.DashboardServerService
import nl.robbertvdzon.llm.dashboard.impl.MnistSessionData
import nl.robbertvdzon.llm.dashboard.impl.ModelStoreService
import nl.robbertvdzon.llm.dashboard.impl.SmallSessionData
import nl.robbertvdzon.llm.dashboard.impl.TrainingSessionService
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.digitConfig
import nl.robbertvdzon.llm.image.impl.ImageDataService
import nl.robbertvdzon.llm.image.impl.ImageDatasetService
import nl.robbertvdzon.llm.image.impl.VariantGeneratorService
import nl.robbertvdzon.llm.mnist.impl.MnistDataService
import nl.robbertvdzon.llm.model.impl.ModelFactoryService
import nl.robbertvdzon.llm.training.impl.NetworkTrainingService
import java.io.File

private const val DEFAULT_PORT = 8765

// Start het dashboard voor de cijferherkenning. Stoppen: het programma stoppen.
fun main() {
    val imageData: ImageData = ImageDataService(digitConfig.width, digitConfig.height)
    val small: SessionData =
        SmallSessionData(digitConfig, imageData, ImageDatasetService(imageData, VariantGeneratorService()))
    val mnist: SessionData = MnistSessionData(MnistDataService(File("data/mnist")))

    // Iedere modus heeft zijn eigen model en zijn eigen opslagbestand.
    val server: DashboardServer = DashboardServerService(
        mapOf(
            "small" to lazy { session(small, "saved-models/cijfermodel.properties") },
            "mnist" to lazy { session(mnist, "saved-models/mnist.properties") },
        )
    )

    // Een andere poort kan met de omgevingsvariabele PORT.
    server.start(System.getenv("PORT")?.toInt() ?: DEFAULT_PORT)
    // De webserver draait in een eigen thread; houd het programma in leven.
    Thread.currentThread().join()
}

private fun session(data: SessionData, fileName: String): TrainingSession {
    val models = ModelFactoryService()

    return TrainingSessionService(
        data = data,
        seed = digitConfig.modelSeed,
        models = models,
        training = NetworkTrainingService(),
        store = ModelStoreService(File(fileName), data, models),
    )
}
