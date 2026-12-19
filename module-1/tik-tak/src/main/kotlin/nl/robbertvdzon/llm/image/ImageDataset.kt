package nl.robbertvdzon.llm.image

// De drie gescheiden sets. In training staan de originelen en hun varianten.
data class ImageDataset(
    val training: List<Drawing>,
    val validation: List<Drawing>,
    val test: List<Drawing>,
)

interface ImageDatasetBuilder {
    fun build(config: ImageTaskConfig): ImageDataset
}
