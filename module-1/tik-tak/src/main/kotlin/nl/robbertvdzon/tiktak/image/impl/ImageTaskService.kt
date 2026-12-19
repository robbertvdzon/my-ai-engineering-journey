package nl.robbertvdzon.tiktak.image.impl

import nl.robbertvdzon.tiktak.image.ImageData
import nl.robbertvdzon.tiktak.image.ImageReport
import nl.robbertvdzon.tiktak.image.ImageTask
import nl.robbertvdzon.tiktak.image.ImageTaskConfig

class ImageTaskService : ImageTask {

    override fun checkDrawings(config: ImageTaskConfig) {
        val data: ImageData = ImageDataService(config.width, config.height)
        val report: ImageReport = ImageReportService(data)

        println("\n${config.title}")
        report.printRoundTrip(config.drawings, exampleLabel = 7)
    }
}
