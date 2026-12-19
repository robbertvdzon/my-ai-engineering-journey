package nl.robbertvdzon.llm.dashboard

import nl.robbertvdzon.llm.common.VectorExample

// Wat een trainingssessie van een soort plaatjes moet weten: het raster en de voorbeelden.
interface SessionData {
    val width: Int
    val height: Int
    val classCount: Int
    val defaultSettings: RunSettings

    fun datasets(settings: RunSettings): SessionDatasets

    // Een voorbeeld om in het dashboard te laden.
    fun example(index: Int): VectorExample
}

class SessionDatasets(val training: List<VectorExample>, val validation: List<VectorExample>)
