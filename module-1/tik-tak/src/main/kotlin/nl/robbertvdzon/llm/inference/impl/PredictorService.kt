package nl.robbertvdzon.llm.inference.impl

import nl.robbertvdzon.llm.inference.InvalidInputException
import nl.robbertvdzon.llm.inference.Predictor
import nl.robbertvdzon.llm.inference.TokenPrediction
import nl.robbertvdzon.llm.tokenizer.Tokenizer
import nl.robbertvdzon.llm.transformer.Transformer

class PredictorService(
    private val tokenizer: Tokenizer,
    private val model: Transformer,
) : Predictor {

    override fun predictNextToken(text: String): TokenPrediction {
        if (text.isBlank()) throw InvalidInputException("De tekst is leeg")

        // Zonder <eos>: we willen juist weten wat er na de tekst komt.
        val tokenIds = tokenizer.encode(text).dropLast(1)
        val limit = model.config.contextLimit
        if (tokenIds.size > limit) {
            throw InvalidInputException("Te lang: ${tokenIds.size} tokens (met <bos>), de limiet is $limit")
        }

        // Alleen de laatste positie gaat over het token na de hele invoer. Greedy: de hoogste score.
        val scores = model.scores(tokenIds).last()
        val bestId = scores.indices.maxBy { scores[it] }

        return TokenPrediction(tokenIds, scores, tokenizer.vocabulary[bestId])
    }
}
