package nl.robbertvdzon.hkh.zoek.hybrid

import nl.robbertvdzon.hkh.zoek.SearchEngine

// Een zoekmachine in een hybride combinatie, met het label waaronder hij in de rapporten staat
// en het gewicht in de RRF-score. Gewicht 0 betekent: niet gebruiken.
data class HybridComponent(
    val label: String,
    val engine: SearchEngine,
    val weight: Double,
)
