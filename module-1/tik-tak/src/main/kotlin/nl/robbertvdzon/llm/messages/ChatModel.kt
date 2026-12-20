package nl.robbertvdzon.llm.messages

// Het antwoord van een model op een bericht.
class ChatAnswer(
    val text: String,
    val inputTokens: Int,
    val modelInput: String, // wat het model echt te zien kreeg, voor de serverlog
)

// Een model achter de Messages-route. Ieder model verwerkt de tekst op zijn eigen manier.
interface ChatModel {
    val name: String

    fun answer(messageText: String): ChatAnswer
}
