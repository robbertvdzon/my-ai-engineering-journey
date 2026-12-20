package nl.robbertvdzon.llm.tokenizer

import nl.robbertvdzon.llm.common.ModelConfig
import nl.robbertvdzon.llm.model.TrainableModel

// Alles wat nodig is om later hetzelfde te voorspellen.
data class TokenModel(
    val vocabulary: List<String>,
    val contextLength: Int,
    val config: ModelConfig,
    val model: TrainableModel,
)

interface TokenModelStore {
    val location: String

    fun save(tokenModel: TokenModel)

    fun load(): TokenModel
}
