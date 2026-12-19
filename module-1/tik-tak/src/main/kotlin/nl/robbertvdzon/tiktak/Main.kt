package nl.robbertvdzon.tiktak

import nl.robbertvdzon.tiktak.image.ImageTask
import nl.robbertvdzon.tiktak.image.digitConfig
import nl.robbertvdzon.tiktak.image.impl.ImageTaskService
import nl.robbertvdzon.tiktak.model.impl.ModelFactoryService
import nl.robbertvdzon.tiktak.text.TextTask
import nl.robbertvdzon.tiktak.text.impl.TextTaskService
import nl.robbertvdzon.tiktak.text.tikTakConfig
import nl.robbertvdzon.tiktak.training.impl.TrainingService

// Hier kies je welke implementaties gebruikt worden en welke taken draaien.
fun main() {
    val textTask: TextTask = TextTaskService(ModelFactoryService(), TrainingService())
    val imageTask: ImageTask = ImageTaskService()

    textTask.trainAndReport(tikTakConfig)
    imageTask.checkDrawings(digitConfig)
}
