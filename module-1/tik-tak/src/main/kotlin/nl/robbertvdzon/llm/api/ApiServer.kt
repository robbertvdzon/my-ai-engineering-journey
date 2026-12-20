package nl.robbertvdzon.llm.api

// De HTTP-laag: leest het verzoek, roept de voorspelfunctie aan en verpakt het antwoord.
interface ApiServer {
    // Alleen bereikbaar vanaf deze computer.
    fun start(port: Int)
}
