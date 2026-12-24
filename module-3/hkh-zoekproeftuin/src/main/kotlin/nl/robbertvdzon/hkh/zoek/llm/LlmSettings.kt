package nl.robbertvdzon.hkh.zoek.llm

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

// De API-sleutel hoort hier bewust niet bij: die staat alleen in een omgevingsvariabele (OPENROUTER_TOKEN of OPENROUTER_API_KEY),
// nooit in een bestand of in de repository.
data class LlmSettings(
    val url: String,
    val model: String,
    val temperature: Double,
    val timeoutSeconds: Long,
    // Vraagt om een JSON-object als antwoord (response_format). Niet elk model ondersteunt dat.
    val jsonMode: Boolean,
    // Bovengrens voor de lengte van het antwoord. OpenRouter reserveert tegoed voor de maximale lengte; zonder grens weigert
    // het (status 402) aanvragen bij een klein tegoed, ook als het antwoord kort is.
    val maxTokens: Int,
)

// Het model is te wisselen met ZOEK_LLM_MODEL, zodat een andere keuze geen bestand wijzigt.
fun loadLlmSettings(): LlmSettings {
    val properties = loadProperties("/zoekproeftuin.properties")
    return LlmSettings(
        url = properties.setting("llm.url", "ZOEK_LLM_URL"),
        model = properties.setting("llm.model", "ZOEK_LLM_MODEL"),
        temperature = properties.setting("llm.temperature").toDouble(),
        timeoutSeconds = properties.setting("llm.timeout.seconden").toLong(),
        jsonMode = properties.setting("llm.json.modus").toBoolean(),
        maxTokens = properties.setting("llm.max.tokens").toInt(),
    )
}

// Eerst OPENROUTER_TOKEN, anders OPENROUTER_API_KEY.
val API_KEY_VARIABLES = listOf("OPENROUTER_TOKEN", "OPENROUTER_API_KEY")
val API_KEY_VARIABLE = API_KEY_VARIABLES.joinToString(" of ")

fun apiKeyOrNull(): String? = API_KEY_VARIABLES.firstNotNullOfOrNull { System.getenv(it)?.takeIf { value -> value.isNotBlank() } }

fun apiKeyAvailable(): Boolean = apiKeyOrNull() != null
