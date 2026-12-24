package nl.robbertvdzon.hkh.zoek.rerank

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

data class RerankSettings(
    val url: String,
    val modelName: String,
    // Langere documenten worden afgekapt: een rerankermodel heeft een maximale invoer en tijd groeit met de lengte.
    val maxCharacters: Int,
)

// Te overschrijven met ZOEK_RERANK_URL.
fun loadRerankSettings(): RerankSettings {
    val properties = loadProperties("/zoekproeftuin.properties")
    return RerankSettings(
        url = properties.setting("rerank.url", "ZOEK_RERANK_URL"),
        modelName = properties.setting("rerank.model"),
        maxCharacters = properties.setting("rerank.max.tekens").toInt(),
    )
}
