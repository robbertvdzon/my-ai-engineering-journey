package nl.robbertvdzon.llm

import nl.robbertvdzon.llm.mnist.MnistConfig
import nl.robbertvdzon.llm.mnist.MnistTask
import nl.robbertvdzon.llm.mnist.impl.MnistDataService
import nl.robbertvdzon.llm.mnist.impl.MnistReportService
import nl.robbertvdzon.llm.mnist.impl.MnistTaskService
import nl.robbertvdzon.llm.model.impl.ModelFactoryService
import nl.robbertvdzon.llm.training.impl.NetworkTrainingService
import java.io.File

// Traint en test het cijfermodel op MNIST. De bestanden staan in data/mnist.
fun main() {
    val task: MnistTask = MnistTaskService(
        data = MnistDataService(File("data/mnist")),
        models = ModelFactoryService(),
        training = NetworkTrainingService(),
        report = MnistReportService(),
    )
    task.trainAndTest(MnistConfig())
}
