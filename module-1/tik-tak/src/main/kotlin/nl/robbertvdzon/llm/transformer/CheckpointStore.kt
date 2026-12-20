package nl.robbertvdzon.llm.transformer

// Alles wat nodig is om het getrainde model later te laden.
class Checkpoint(
    val vocabulary: List<String>,
    val datasetVersion: String,
    val model: Transformer,
)

interface CheckpointStore {
    val location: String

    fun save(checkpoint: Checkpoint)

    fun load(): Checkpoint
}
