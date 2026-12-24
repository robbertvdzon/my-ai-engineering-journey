package nl.robbertvdzon.hkh.zoek.embedding

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

data class EmbeddingSettings(
    // "ollama" (lokaal) of "openrouter" (de teksten gaan het internet op).
    val provider: String,
    val url: String,
    val model: String,
    // Hoeveel teksten per aanvraag naar de aanbieder gaan.
    val batchSize: Int,
)

// Het model staat in zoekproeftuin.properties. Met ZOEK_EMBEDDING_MODEL is een ander model te proberen,
// bijvoorbeeld qwen3-embedding:0.6b, zonder de code of het bestand aan te raken. Met ZOEK_EMBEDDING_PROVIDER=openrouter
// gaat het via OpenRouter (modelnaam dan bijvoorbeeld baai/bge-m3; de URL staat bij embedding.url.openrouter).
fun loadEmbeddingSettings(): EmbeddingSettings {
    val properties = loadProperties("/zoekproeftuin.properties")
    val provider = properties.setting("embedding.provider", "ZOEK_EMBEDDING_PROVIDER")
    return EmbeddingSettings(
        provider = provider,
        url = if (provider == "openrouter") properties.setting("embedding.url.openrouter") else properties.setting("embedding.url", "ZOEK_EMBEDDING_URL"),
        model = properties.setting("embedding.model", "ZOEK_EMBEDDING_MODEL"),
        batchSize = properties.setting("embedding.batchsize").toInt(),
    )
}
