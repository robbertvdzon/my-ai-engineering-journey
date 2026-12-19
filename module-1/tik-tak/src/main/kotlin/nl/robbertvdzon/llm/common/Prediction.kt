package nl.robbertvdzon.llm.common

// De drie tussenresultaten van een forward pass.
class Prediction(
    val hidden: DoubleArray,        // waarden na de verborgen laag (na ReLU)
    val scores: DoubleArray,        // een score per antwoord
    val probabilities: DoubleArray, // een kans per antwoord, samen 1.0
) {
    // Het antwoord met de hoogste kans.
    val predictedId: Int = probabilities.indices.maxBy { probabilities[it] }
}
