package nl.robbertvdzon.llm.common

// De afmetingen van een model.
data class ModelConfig(
    val inputCount: Int,     // aantal mogelijke invoeren
    val embeddingWidth: Int, // aantal getallen waarmee een invoer beschreven wordt
    val outputCount: Int,    // aantal mogelijke antwoorden
)
