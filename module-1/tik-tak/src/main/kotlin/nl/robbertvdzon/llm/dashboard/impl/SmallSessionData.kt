package nl.robbertvdzon.llm.dashboard.impl

import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.dashboard.RunSettings
import nl.robbertvdzon.llm.dashboard.SessionData
import nl.robbertvdzon.llm.dashboard.SessionDatasets
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.ImageDatasetBuilder
import nl.robbertvdzon.llm.image.ImageTaskConfig

// De eigen tekeningen van 5 x 7.
class SmallSessionData(
    private val config: ImageTaskConfig,
    private val data: ImageData,
    private val builder: ImageDatasetBuilder,
) : SessionData {

    override val width = config.width
    override val height = config.height
    override val classCount = config.classCount
    override val defaultSettings = RunSettings()

    override fun datasets(settings: RunSettings): SessionDatasets {
        val dataset = builder.build(
            config.copy(
                variantsPerDrawing = settings.variantsPerDrawing,
                maxChangedPixels = settings.maxChangedPixels,
            )
        )
        return SessionDatasets(
            training = dataset.training.map { data.toExample(it) },
            validation = dataset.validation.map { data.toExample(it) },
        )
    }

    override fun example(index: Int): VectorExample =
        data.toExample(config.drawings[index.mod(config.drawings.size)])
}
