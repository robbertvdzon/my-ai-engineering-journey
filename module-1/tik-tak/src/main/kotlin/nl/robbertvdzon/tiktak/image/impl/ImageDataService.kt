package nl.robbertvdzon.tiktak.image.impl

import nl.robbertvdzon.tiktak.image.Drawing
import nl.robbertvdzon.tiktak.image.ImageData
import nl.robbertvdzon.tiktak.image.ImageExample

private const val FILLED = '#'
private const val EMPTY = '.'

class ImageDataService(private val width: Int, private val height: Int) : ImageData {

    // Rij voor rij, van links naar rechts: '#' wordt 1.0 en '.' wordt 0.0.
    override fun toExample(drawing: Drawing): ImageExample {
        require(drawing.rows.size == height && drawing.rows.all { it.length == width }) {
            "Tekening ${drawing.label} moet $width x $height zijn"
        }

        val pixels = drawing.rows.joinToString("").map { pixel ->
            require(pixel == FILLED || pixel == EMPTY) { "Onbekend teken: $pixel" }
            if (pixel == FILLED) 1.0 else 0.0
        }
        return ImageExample(pixels.toDoubleArray(), drawing.label)
    }

    // Verdeel de getallen weer in rijen.
    override fun toRows(pixels: DoubleArray): List<String> =
        pixels.toList()
            .chunked(width)
            .map { row -> row.map { if (it == 1.0) FILLED else EMPTY }.joinToString("") }
}
