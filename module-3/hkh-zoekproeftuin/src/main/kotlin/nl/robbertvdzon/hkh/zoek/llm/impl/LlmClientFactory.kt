package nl.robbertvdzon.hkh.zoek.llm.impl

import nl.robbertvdzon.hkh.zoek.llm.LlmClient
import nl.robbertvdzon.hkh.zoek.llm.LlmSettings
import nl.robbertvdzon.hkh.zoek.llm.loadLlmSettings
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

const val PROVIDER_OLLAMA = "ollama"
const val PROVIDER_OPENROUTER = "openrouter"

// Maakt de client voor een aanbieder en model. "ollama" is lokaal (de URL staat bij ollama.url),
// "openrouter" stuurt de prompts naar het internet.
fun createLlmClient(provider: String, model: String, base: LlmSettings = loadLlmSettings()): LlmClient = when (provider) {
    PROVIDER_OLLAMA -> OllamaLlmClient(loadProperties("/zoekproeftuin.properties").setting("ollama.url", "ZOEK_OLLAMA_URL"), model, base.temperature, base.timeoutSeconds * 5)
    PROVIDER_OPENROUTER -> OpenRouterLlmClient(base.copy(model = model))
    else -> error("Onbekende aanbieder '$provider' (verwacht $PROVIDER_OLLAMA of $PROVIDER_OPENROUTER)")
}
