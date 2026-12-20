package nl.robbertvdzon.llm.inference

// Wat het model van een tekst maakt.
class TokenPrediction(
    val tokenIds: List<Int>,  // de invoer: <bos> en de woorden, zonder <eos>
    val scores: DoubleArray,  // de scores van de laatste positie, een per token
    val nextToken: String,
)

// De invoer deugt niet: leeg of te lang.
class InvalidInputException(message: String) : IllegalArgumentException(message)

// De ene voorspelfunctie, voor zowel de directe aanroep als de REST-route.
interface Predictor {
    fun predictNextToken(text: String): TokenPrediction
}
