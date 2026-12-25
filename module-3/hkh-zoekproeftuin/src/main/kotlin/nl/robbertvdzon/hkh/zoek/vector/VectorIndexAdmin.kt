package nl.robbertvdzon.hkh.zoek.vector

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import java.util.Properties

// Instellingen van de HNSW-index (zie zoekproeftuin.properties, hnsw.*).
data class HnswSettings(
    val dimensions: Int,
    // Aantal verbindingen per knoop in de graaf: meer is nauwkeuriger, trager te bouwen en groter.
    val m: Int,
    // Hoeveel kandidaten bij het bouwen worden bekeken: meer is nauwkeuriger en trager te bouwen.
    val efConstruction: Int,
    // Standaard aantal kandidaten bij het zoeken; per zoekactie aan te passen.
    val efSearch: Int,
    val maintenanceWorkMem: String,
)

data class IndexBuildResult(val milliseconds: Long, val sizeBytes: Long)

// Beheert de HNSW-index op de vectoren van één schema.
interface VectorIndexAdmin {
    fun exists(schema: String): Boolean
    fun build(schema: String, settings: HnswSettings): IndexBuildResult
    fun drop(schema: String)
    fun sizeBytes(schema: String): Long
    // Grootte van de tabel met vectoren zelf (zonder index), ter vergelijking.
    fun tableBytes(schema: String): Long
}

fun loadHnswSettings(properties: Properties = loadProperties("/zoekproeftuin.properties")): HnswSettings = HnswSettings(
    dimensions = properties.setting("hnsw.dimensies").toInt(),
    m = properties.setting("hnsw.m").toInt(),
    efConstruction = properties.setting("hnsw.ef.construction").toInt(),
    efSearch = properties.setting("hnsw.ef.search").toInt(),
    maintenanceWorkMem = properties.setting("hnsw.onderhoudsgeheugen"),
)
