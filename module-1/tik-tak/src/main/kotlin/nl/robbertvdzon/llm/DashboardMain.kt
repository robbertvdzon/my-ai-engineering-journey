package nl.robbertvdzon.llm

import nl.robbertvdzon.llm.dashboard.DashboardServer
import nl.robbertvdzon.llm.dashboard.ModelStore
import nl.robbertvdzon.llm.dashboard.TrainingSession
import nl.robbertvdzon.llm.dashboard.impl.DashboardServerService
import nl.robbertvdzon.llm.dashboard.impl.ModelStoreService
import nl.robbertvdzon.llm.dashboard.impl.TrainingSessionService
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.digitConfig
import nl.robbertvdzon.llm.image.impl.ImageDataService
import nl.robbertvdzon.llm.image.impl.ImageDatasetService
import nl.robbertvdzon.llm.image.impl.VariantGeneratorService
import nl.robbertvdzon.llm.model.impl.ModelFactoryService
import nl.robbertvdzon.llm.training.impl.NetworkTrainingService
import java.io.File

private const val PORT = 8765

// Start het dashboard voor de cijferherkenning. Stoppen: het programma stoppen.
fun main() {
    val data: ImageData = ImageDataService(digitConfig.width, digitConfig.height)
    val models = ModelFactoryService()
    val store: ModelStore = ModelStoreService(File("saved-models/cijfermodel.properties"), digitConfig, models)
    val session: TrainingSession = TrainingSessionService(
        config = digitConfig,
        data = data,
        datasets = ImageDatasetService(data, VariantGeneratorService()),
        models = models,
        training = NetworkTrainingService(),
        store = store,
    )
    val server: DashboardServer = DashboardServerService(session)

    server.start(PORT)
    // De webserver draait in een eigen thread; houd het programma in leven.
    Thread.currentThread().join()
}
