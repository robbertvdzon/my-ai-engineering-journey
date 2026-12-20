package nl.robbertvdzon.llm.transformer

// Instellingen van de proef: model, data en training.
data class TransformerTaskConfig(
    val vocabulary: List<String>,
    val model: TransformerConfig,
    val pattern: List<String>,           // dit patroon herhaalt zich in iedere reeks
    val trainingLengths: List<Int>,      // aantallen woorden per trainingsreeks
    val validationLengths: List<Int>,
    val datasetVersion: String,
    val steps: Int,
    val learningRate: Double,
)

interface TransformerTask {
    fun run(config: TransformerTaskConfig)
}
