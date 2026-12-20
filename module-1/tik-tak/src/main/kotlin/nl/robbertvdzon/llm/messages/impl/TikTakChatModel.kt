package nl.robbertvdzon.llm.messages.impl

import nl.robbertvdzon.llm.inference.InvalidInputException
import nl.robbertvdzon.llm.inference.Predictor
import nl.robbertvdzon.llm.messages.ChatAnswer
import nl.robbertvdzon.llm.messages.ChatModel
import nl.robbertvdzon.llm.messages.InputFilter

// Tik-Tak: eerst de bekende woorden filteren, dan het volgende token voorspellen.
class TikTakChatModel(
    override val name: String,
    private val filter: InputFilter,
    private val predictor: Predictor,
) : ChatModel {

    override fun answer(messageText: String): ChatAnswer {
        val input = filter.filter(messageText)
        if (input.isEmpty()) {
            throw InvalidInputException("Er blijft geen bruikbaar woord over in het laatste user-bericht")
        }
        val prediction = predictor.predictNextToken(input)

        return ChatAnswer(prediction.nextToken, prediction.tokenIds.size, input)
    }
}
