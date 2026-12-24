package nl.robbertvdzon.hkh.zoek.hybrid

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import java.util.Properties

// Een variant van de hybride zoekmachine: een naam en het gewicht per zoekmachine (op label).
data class HybridVariant(
    val id: String,
    val description: String,
    val weights: Map<String, Double>,
)

data class HybridSettings(
    val rrfK: Int,
    val candidates: Int,
    val variants: List<HybridVariant>,
    // De variant die de CLI en de reranker-proef gebruiken.
    val defaultVariantId: String,
) {
    fun variant(id: String): HybridVariant = variants.firstOrNull { it.id == id } ?: error("Onbekende hybrid-variant '$id'")
}

private const val VARIANT_PREFIX = "hybrid.variant."

// Leest de hybrid-instellingen uit zoekproeftuin.properties. Een variant staat er als
//   hybrid.variant.A=gebalanceerd;fts=1,fuzzy=1,vector=1
fun loadHybridSettings(properties: Properties = loadProperties("/zoekproeftuin.properties")): HybridSettings {
    val variants = properties.stringPropertyNames()
        .filter { it.startsWith(VARIANT_PREFIX) }
        .sorted()
        .map { key ->
            val (description, weights) = properties.getProperty(key).split(';', limit = 2).map { it.trim() }
            HybridVariant(
                id = key.removePrefix(VARIANT_PREFIX),
                description = description,
                weights = weights.split(',').associate { pair ->
                    val (label, weight) = pair.split('=').map { it.trim() }
                    label to weight.toDouble()
                },
            )
        }
    return HybridSettings(
        rrfK = properties.setting("hybrid.rrf.k", "ZOEK_RRF_K").toInt(),
        candidates = properties.setting("hybrid.kandidaten").toInt(),
        variants = variants,
        defaultVariantId = properties.setting("hybrid.standaardvariant"),
    )
}
