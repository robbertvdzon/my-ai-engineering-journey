package nl.robbertvdzon.llm.messages.impl

import nl.robbertvdzon.llm.image.Drawing
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.inference.InvalidInputException
import nl.robbertvdzon.llm.messages.ChatAnswer
import nl.robbertvdzon.llm.messages.ChatModel
import nl.robbertvdzon.llm.model.NetworkModel

// Cijferherkenning: het bericht is een raster van '#' en '.', het antwoord het cijfer met de hoogste kans.
class DigitChatModel(
    override val name: String,
    private val width: Int,
    private val height: Int,
    private val imageData: ImageData,
    private val model: NetworkModel,
) : ChatModel {

    private val validRow = Regex("[.#]{$width}")

    override fun answer(messageText: String): ChatAnswer {
        val rows = messageText.trim().lines().map { it.trim() }
        if (rows.size != height || !rows.all { validRow.matches(it) }) {
            throw InvalidInputException("Verwacht precies $height regels van $width tekens met alleen '.' en '#'")
        }

        // Dezelfde omzetting als bij het trainen, dus dezelfde pixelvolgorde. Het label telt hier niet.
        val pixels = imageData.toExample(Drawing(0, rows)).inputs
        val digit = model.forward(pixels).predictedId

        return ChatAnswer(digit.toString(), pixels.size, rows.joinToString("/"))
    }
}
