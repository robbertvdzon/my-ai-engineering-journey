package nl.robbertvdzon.hkh.zoek.embedding

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

data class EmbeddingSettings(
    val url: String,
    val model: String,
    // Hoeveel teksten per aanvraag naar Ollama gaan.
    val batchSize: Int,
)

// Het model staat in zoekproeftuin.properties. Met ZOEK_EMBEDDING_MODEL is een ander model te proberen,
// bijvoorbeeld qwen3-embedding:0.6b, zonder de code of het bestand aan te raken.
fun loadEmbeddingSettings(): EmbeddingSettings {
    val properties = loadProperties("/zoekproeftuin.properties")
    return EmbeddingSettings(
        url = properties.setting("embedding.url", "ZOEK_EMBEDDING_URL"),
        model = properties.setting("embedding.model", "ZOEK_EMBEDDING_MODEL"),
        batchSize = properties.setting("embedding.batchsize").toInt(),
    )
}
