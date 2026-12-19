package nl.robbertvdzon.tiktak

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

private val vocabulary = mapOf("tik" to 0, "tak" to 1)

private val embeddingWeights = arrayOf(
    doubleArrayOf(1.0, 0.5),
    doubleArrayOf(0.5, 1.0),
)

private val outputWeights: Array<DoubleArray> = arrayOf(
    doubleArrayOf(-1.0, 1.0),
    doubleArrayOf(1.0, -1.0),
)

private fun tokenize(text: String): IntArray {
    val list = text.split(" ").map{
        vocabulary[it]?:-1
    }
    return list.toIntArray()
}

private fun trainingPairs(tokenIds: IntArray): List<Pair<Int, Int>> {
    // Elk paar: het huidige token als invoer, het volgende token als doel.
    return tokenIds.toList().zipWithNext()
}

// Score per mogelijk volgend woord: de embedding (rij van E) maal W.
private fun forward(id: Int): DoubleArray {
    val embedding = embeddingWeights[id]
    return DoubleArray(vocabulary.size) { nextWordId ->
        embedding.indices.sumOf { position ->
            embedding[position] * outputWeights[position][nextWordId]
        }
    }
}

// Maakt van scores kansen die samen 1.0 zijn.
private fun softmax(scores: DoubleArray): DoubleArray {
    // De hoogste score eraf trekken verandert de kansen niet,
    // maar voorkomt dat exp() te groot wordt.
    val highest = scores.max()
    val exponents = scores.map { exp(it - highest) }
    val total = exponents.sum()

    return exponents.map { it / total }.toDoubleArray()
}

// Het token-ID met de hoogste waarde (bij gelijke waarden de eerste).
private fun mostLikely(values: DoubleArray): Int =
    values.indices.maxBy { values[it] }

// Geeft alleen de nieuwe tokens terug, dus zonder startId.
private fun generate(startId: Int, newTokenCount: Int): IntArray {
    var currentId = startId

    return IntArray(newTokenCount) {
        currentId = mostLikely(forward(currentId))
        currentId
    }
}

// Hoe minder kans op het juiste token, hoe hoger de loss.
private fun loss(probabilities: DoubleArray, targetId: Int): Double =
    -ln(probabilities[targetId])

fun main() {
    val tokenIds = tokenize("tik tak tik")
    val pairs = trainingPairs(tokenIds)
    println("Tokens: ${tokenIds.contentToString()}")
    println("Trainingsparen: $pairs")

    // Stap 1: kansen na tik en tak.
    for ((word, id) in vocabulary) {
        val probabilities = softmax(forward(id))
        check(abs(probabilities.sum() - 1.0) < 1e-9) { "Kansen tellen niet op tot 1.0" }
        println("Kansen na $word: ${probabilities.contentToString()}")
    }

    // Stap 2: vier nieuwe tokens, beginnend bij tik.
    println("Gegenereerd na tik: ${generate(startId = 0, newTokenCount = 4).contentToString()}")

    // Stap 3: gemiddelde loss, vergeleken met altijd 50/50.
    val modelLoss = pairs.map { (inputId, targetId) -> loss(softmax(forward(inputId)), targetId) }.average()
    val baselineLoss = pairs.map { (_, targetId) -> loss(doubleArrayOf(0.5, 0.5), targetId) }.average()
    println("Gemiddelde loss Tik-Tak: $modelLoss")
    println("Gemiddelde loss 50/50: $baselineLoss")

    // Stap 4: zelfde gekozen token, andere loss.
    for (probabilities in listOf(doubleArrayOf(0.4, 0.6), doubleArrayOf(0.2, 0.8))) {
        println(
            "${probabilities.contentToString()}: gekozen ID ${mostLikely(probabilities)}, " +
                "loss ${loss(probabilities, targetId = 1)}"
        )
    }
}
