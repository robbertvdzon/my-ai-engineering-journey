package nl.robbertvdzon.tiktak.image.impl

import nl.robbertvdzon.tiktak.image.Drawing
import nl.robbertvdzon.tiktak.image.ImageData
import nl.robbertvdzon.tiktak.image.ImageReport

class ImageReportService(private val data: ImageData) : ImageReport {

    override fun printRoundTrip(drawings: List<Drawing>, exampleLabel: Int) {
        for (drawing in drawings) {
            val rebuilt = data.toRows(data.toExample(drawing).pixels)
            check(rebuilt == drawing.rows) { "Tekening ${drawing.label} komt niet gelijk terug" }
        }
        println("Alle ${drawings.size} tekeningen komen exact terug uit hun getallen.")

        printExample(drawings.first { it.label == exampleLabel })
    }

    // Het origineel en de teruggebouwde versie naast elkaar.
    private fun printExample(drawing: Drawing) {
        val example = data.toExample(drawing)
        val rebuilt = data.toRows(example.pixels)

        println("\nLabel ${example.label}, ${example.pixels.size} pixelwaarden")
        println("origineel   terug")
        drawing.rows.zip(rebuilt).forEach { (original, copy) ->
            println("${original.padEnd(12)}$copy")
        }
    }
}
