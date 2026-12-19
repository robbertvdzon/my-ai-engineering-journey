package nl.robbertvdzon.llm.image

import nl.robbertvdzon.llm.common.VectorExample

// Zet tekeningen om naar getallen en weer terug.
interface ImageData {
    // De pixels rij voor rij, met het label als juiste antwoord.
    fun toExample(drawing: Drawing): VectorExample

    fun toRows(pixels: DoubleArray): List<String>
}
