package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.hybrid.HybridComponent
import nl.robbertvdzon.hkh.zoek.hybrid.HybridSettings

// Zet de hybride zoekmachine van een variant uit zoekproeftuin.properties in elkaar: FTS, fuzzy en vector (bge-m3)
// op één schema, met de gewichten van de variant.
fun createHybridSearch(
    variantId: String,
    settings: HybridSettings,
    database: Database,
    embeddingService: EmbeddingService,
    schema: String,
): HybridSearchEngine {
    val variant = settings.variant(variantId)
    val engines = mapOf(
        "fts" to PostgresSearchEngine(database, schema = schema),
        "fuzzy" to PostgresTrigramSearchEngine(database, schema = schema),
        "vector" to VectorSearchEngine(database, embeddingService, schema = schema, limit = settings.candidates),
    )
    val components = variant.weights.map { (label, weight) ->
        HybridComponent(label, engines[label] ?: error("Onbekende zoekmachine '$label' in variant $variantId"), weight)
    }
    return HybridSearchEngine(components, settings.rrfK, settings.candidates, "Hybrid $variantId — ${variant.description}")
}
