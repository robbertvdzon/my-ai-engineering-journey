package nl.robbertvdzon.llm.image.impl

import nl.robbertvdzon.llm.image.Drawing
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.ImageDataset
import nl.robbertvdzon.llm.image.ImageDatasetBuilder
import nl.robbertvdzon.llm.image.ImageTaskConfig
import nl.robbertvdzon.llm.image.VariantGenerator

class ImageDatasetService(
    private val data: ImageData,
    private val generator: VariantGenerator,
) : ImageDatasetBuilder {

    // De tekeningen zijn al verdeeld; alleen de trainingsset krijgt varianten.
    override fun build(config: ImageTaskConfig): ImageDataset {
        val variants = generator.variants(
            config.drawings, config.variantsPerDrawing, config.maxChangedPixels, config.seed,
        )
        val again = generator.variants(
            config.drawings, config.variantsPerDrawing, config.maxChangedPixels, config.seed,
        )
        check(variants == again) { "Dezelfde seed geeft andere varianten" }

        val dataset = ImageDataset(
            training = config.drawings + variants,
            validation = config.validationDrawings,
            test = config.testDrawings,
        )
        checkNoOverlap(dataset)
        return dataset
    }

    // Geen enkele pixelvector mag in meer dan een set zitten.
    private fun checkNoOverlap(dataset: ImageDataset) {
        fun vectors(drawings: List<Drawing>) = drawings.map { data.toExample(it).inputs.toList() }.toSet()

        val training = vectors(dataset.training)
        val validation = vectors(dataset.validation)
        val test = vectors(dataset.test)

        check(training.intersect(validation).isEmpty()) { "Zelfde tekening in training en validatie" }
        check(training.intersect(test).isEmpty()) { "Zelfde tekening in training en test" }
        check(validation.intersect(test).isEmpty()) { "Zelfde tekening in validatie en test" }
    }
}
