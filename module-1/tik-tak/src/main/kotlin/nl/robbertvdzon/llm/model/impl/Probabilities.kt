package nl.robbertvdzon.llm.model.impl

import kotlin.math.exp
import kotlin.math.ln

// Gedeeld door beide modellen.

// Maakt van scores kansen die samen 1.0 zijn.
internal fun softmax(scores: DoubleArray): DoubleArray {
    // De hoogste score eraf trekken verandert de kansen niet,
    // maar voorkomt dat exp() te groot wordt.
    val highest = scores.max()
    val exponents = scores.map { exp(it - highest) }
    val total = exponents.sum()

    return exponents.map { it / total }.toDoubleArray()
}

// Hoe minder kans op het juiste antwoord, hoe hoger de straf.
internal fun crossEntropy(probabilities: DoubleArray, targetId: Int): Double =
    -ln(probabilities[targetId])
