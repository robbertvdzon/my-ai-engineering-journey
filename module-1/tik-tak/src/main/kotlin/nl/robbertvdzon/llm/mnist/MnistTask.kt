package nl.robbertvdzon.llm.mnist

// De trainingsinstellingen van een MNIST-run.
data class MnistConfig(
    val trainingCount: Int = 5000,
    val batchSize: Int = 64,
    val epochs: Int = 5,
    val learningRate: Double = 0.1,
    val hiddenCount: Int = 16,
    val seed: Int = 42,
)

interface MnistTask {
    // Train een nieuw model en meet het op de testset.
    fun trainAndTest(config: MnistConfig)
}
