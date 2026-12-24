package nl.robbertvdzon.hkh.zoek.benchmark

// De samenvatting van één zoekmachine over alle vragen, om machines naast elkaar te zetten.
data class EngineSummary(
    val engineName: String,
    val recallAtK: Double,
    val precisionAtK: Double,
    val averageTimeMs: Double,
    // Treffers bij vragen waar geen bron het antwoord geeft. Elke treffer daar is ruis.
    val hitsWithoutSource: Int,
    // Gemiddelde tijd per stap, leeg bij zoekmachines zonder stappen.
    val averageStepTimingsMs: Map<String, Double> = emptyMap(),
)
