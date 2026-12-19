package nl.robbertvdzon.llm.image.impl

import nl.robbertvdzon.llm.image.Drawing
import nl.robbertvdzon.llm.image.ImageData
import nl.robbertvdzon.llm.image.ImageDataset
import nl.robbertvdzon.llm.image.ImageReport

class ImageReportService(private val data: ImageData) : ImageReport {

    override fun printRoundTrip(drawings: List<Drawing>, exampleLabel: Int) {
        for (drawing in drawings) {
            val rebuilt = data.toRows(data.toExample(drawing).pixels)
            check(rebuilt == drawing.rows) { "Tekening ${drawing.label} komt niet gelijk terug" }
        }
        println("Alle ${drawings.size} tekeningen komen exact terug uit hun getallen.")

        printExample(drawings.first { it.label == exampleLabel })
    }

    override fun printDataset(dataset: ImageDataset, exampleLabels: List<Int>) {
        fun labels(drawings: List<Drawing>) = drawings.map { it.label }.joinToString()

        println("Training:  ${dataset.training.size} voorbeelden")
        println("Validatie: ${dataset.validation.size} voorbeelden, cijfers ${labels(dataset.validation)}")
        println("Test:      ${dataset.test.size} voorbeelden, cijfers ${labels(dataset.test)}")
        println("Dezelfde seed geeft dezelfde varianten en geen tekening staat in twee sets.")

        exampleLabels.forEach { label -> printVariants(dataset.training.filter { it.label == label }) }
    }

    // Het eerste voorbeeld is het origineel, de rest zijn de varianten.
    private fun printVariants(drawings: List<Drawing>) {
        println("\nCijfer ${drawings.first().label}: origineel en ${drawings.size - 1} varianten")
        drawings.first().rows.indices.forEach { row ->
            println(drawings.joinToString("    ") { it.rows[row] })
        }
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
