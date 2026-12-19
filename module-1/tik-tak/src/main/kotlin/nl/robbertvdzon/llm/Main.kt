package nl.robbertvdzon.llm

import nl.robbertvdzon.llm.image.ImageTask
import nl.robbertvdzon.llm.image.digitConfig
import nl.robbertvdzon.llm.image.impl.ImageTaskService
import nl.robbertvdzon.llm.model.impl.ModelFactoryService
import nl.robbertvdzon.llm.tiktak.TextTask
import nl.robbertvdzon.llm.tiktak.impl.TextTaskService
import nl.robbertvdzon.llm.tiktak.tikTakConfig
import nl.robbertvdzon.llm.training.impl.NetworkTrainingService
import nl.robbertvdzon.llm.training.impl.SlopeCheckService
import nl.robbertvdzon.llm.training.impl.TrainingService

// Hier kies je welke implementaties gebruikt worden en welke taken draaien.
fun main() {
    val models = ModelFactoryService()
    val textTask: TextTask = TextTaskService(models, TrainingService())
    val networkTraining = NetworkTrainingService()
    val imageTask: ImageTask = ImageTaskService(models, networkTraining, SlopeCheckService(networkTraining))

    textTask.trainAndReport(tikTakConfig)
    imageTask.checkDrawings(digitConfig)
    imageTask.prepareDataset(digitConfig)
    imageTask.forwardPass(digitConfig)
    imageTask.learn(digitConfig)
    imageTask.compareLearningRates(digitConfig)
}
