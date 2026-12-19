package nl.robbertvdzon.tiktak.image

// Een voorbeeld voor het model: de pixels rij voor rij, en het juiste antwoord.
class ImageExample(val pixels: DoubleArray, val label: Int)

// Zet tekeningen om naar getallen en weer terug.
interface ImageData {
    fun toExample(drawing: Drawing): ImageExample

    fun toRows(pixels: DoubleArray): List<String>
}
