package nl.robbertvdzon.llm.image.impl

import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.ImageDatasetBuilder
import nl.robbertvdzon.llm.image.ImageReport
import nl.robbertvdzon.llm.image.ImageTask
import nl.robbertvdzon.llm.image.ImageTaskConfig

class ImageTaskService : ImageTask {

    override fun checkDrawings(config: ImageTaskConfig) {
        val data: ImageData = ImageDataService(config.width, config.height)
        val report: ImageReport = ImageReportService(data)

        println("\n${config.title}")
        report.printRoundTrip(config.drawings, exampleLabel = 7)
    }

    override fun prepareDataset(config: ImageTaskConfig) {
        val data: ImageData = ImageDataService(config.width, config.height)
        val builder: ImageDatasetBuilder = ImageDatasetService(data, VariantGeneratorService())
        val report: ImageReport = ImageReportService(data)

        println("\nDataset")
        report.printDataset(builder.build(config), exampleLabels = listOf(1, 7, 8))
    }
}
