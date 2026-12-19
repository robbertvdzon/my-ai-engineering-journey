package nl.robbertvdzon.llm.training

import nl.robbertvdzon.llm.common.SlopeComparison
import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.model.TrainableNetwork

interface SlopeCheck {
    // Vergelijkt voor een voorbeeld een cel uit iedere matrix en iedere bias-array.
    fun compare(model: TrainableNetwork, example: VectorExample): List<SlopeComparison>
}
