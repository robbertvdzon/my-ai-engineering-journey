package nl.robbertvdzon.hkh.zoek.embedding

// Zet tekst om in een vector. Wie een vector nodig heeft kent alleen dit, niet Ollama of het model.
interface EmbeddingService {
    // Het model waarmee de vectoren gemaakt zijn. Vectoren van verschillende modellen zijn niet vergelijkbaar.
    val model: String

    // Eén vector per tekst, in dezelfde volgorde.
    fun embed(texts: List<String>): List<FloatArray>

    fun embed(text: String): FloatArray = embed(listOf(text)).single()
}
