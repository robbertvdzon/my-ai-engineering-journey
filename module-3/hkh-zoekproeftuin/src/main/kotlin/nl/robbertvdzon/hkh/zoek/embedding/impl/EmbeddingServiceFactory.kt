package nl.robbertvdzon.hkh.zoek.embedding.impl

import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingSettings

const val EMBEDDING_PROVIDER_OLLAMA = "ollama"
const val EMBEDDING_PROVIDER_OPENROUTER = "openrouter"

// De keuze lokaal of OpenRouter staat in zoekproeftuin.properties (embedding.provider, of ZOEK_EMBEDDING_PROVIDER).
fun createEmbeddingService(settings: EmbeddingSettings): EmbeddingService = when (settings.provider) {
    EMBEDDING_PROVIDER_OLLAMA -> OllamaEmbeddingService(settings)
    EMBEDDING_PROVIDER_OPENROUTER -> OpenRouterEmbeddingService(settings)
    else -> error("Onbekende embedding-aanbieder '${settings.provider}' (verwacht $EMBEDDING_PROVIDER_OLLAMA of $EMBEDDING_PROVIDER_OPENROUTER)")
}
