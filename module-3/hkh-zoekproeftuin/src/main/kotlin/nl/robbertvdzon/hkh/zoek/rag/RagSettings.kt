package nl.robbertvdzon.hkh.zoek.rag

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

data class RagSettings(
    // De hybride variant uit zoekproeftuin.properties (hybrid.variant.<id>).
    val variantId: String,
    val sourceCount: Int,
    // Langere bronnen worden afgekapt; het bewijs moet dan in het begin staan. Dit houdt tokens en kosten in de hand.
    val maxCharactersPerSource: Int,
)

fun loadRagSettings(): RagSettings {
    val properties = loadProperties("/zoekproeftuin.properties")
    return RagSettings(
        variantId = properties.setting("rag.variant"),
        sourceCount = properties.setting("rag.aantal.bronnen", "ZOEK_RAG_AANTAL_BRONNEN").toInt(),
        maxCharactersPerSource = properties.setting("rag.max.tekens.per.bron").toInt(),
    )
}
