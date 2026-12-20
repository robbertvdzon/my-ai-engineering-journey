package nl.robbertvdzon.llm.tokenizer

import nl.robbertvdzon.llm.tiktak.TrainingData

data class TokenizerConfig(
    val vocabulary: List<String>,
    val contextLength: Int,
    val exampleTexts: List<String>,    // om de tokenizer te laten zien
    val trainingTexts: List<String>,
    val validationTexts: List<String>,
)

// Het referentiemodel: het bestaande Tik-Tak-model, dat twee woorden als invoer krijgt.
class ReferenceModel(val data: TrainingData, val embeddingWidth: Int, val seed: Int)

interface TokenizerTask {
    // Toont de tokens en vensters, en controleert opslaan en herladen.
    fun run(config: TokenizerConfig)
}
