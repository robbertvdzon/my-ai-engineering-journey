package nl.robbertvdzon.tiktak.text.impl

import nl.robbertvdzon.tiktak.Example
import nl.robbertvdzon.tiktak.model.Model
import nl.robbertvdzon.tiktak.text.Report
import nl.robbertvdzon.tiktak.text.TrainingData

class ReportService(private val data: TrainingData) : Report {

    // De loss, het aantal goede antwoorden en de kans op ieder goed antwoord.
    override fun printScore(moment: String, model: Model, examples: List<Example>) {
        val correct = examples.count { model.predict(it.inputId) == it.targetId }

        println("\n$moment")
        println("  Loss: ${"%.4f".format(model.averageLoss(examples))}")
        println("  Goed voorspeld: $correct van ${examples.size}")

        for ((inputId, targetId) in examples.distinct().sortedBy { it.inputId }) {
            val chance = model.probabilities(inputId)[targetId] * 100
            println("  ${data.inputName(inputId)} -> ${data.words[targetId]}: ${"%.1f".format(chance)}%")
        }
    }
}
