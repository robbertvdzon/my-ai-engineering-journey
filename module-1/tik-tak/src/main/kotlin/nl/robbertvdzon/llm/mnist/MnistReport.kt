package nl.robbertvdzon.llm.mnist

import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.model.NetworkModel

interface MnistReport {
    fun printImage(example: VectorExample)

    fun printScore(name: String, model: NetworkModel, examples: List<VectorExample>)

    // Toont de eerste fouten, ieder met een ander cijfer.
    fun printMistakes(model: NetworkModel, examples: List<VectorExample>, count: Int)
}
