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

// Gemiddelde loss over de paren, met de gewichten die nu in E en W staan.
private fun averageLoss(pairs: List<Pair<Int, Int>>): Double =
    pairs.map { (inputId, targetId) -> loss(softmax(forward(inputId)), targetId) }.average()

// Schat hoe snel de loss verandert als je alleen deze ene cel verandert.
private fun slope(
    matrix: Array<DoubleArray>,
    row: Int,
    column: Int,
    pairs: List<Pair<Int, Int>>,
): Double {
    val h = 0.00001
    val original = matrix[row][column]

    matrix[row][column] = original + h
    val lossPlus = averageLoss(pairs)

    matrix[row][column] = original - h
    val lossMin = averageLoss(pairs)

    // Zet de cel terug, zodat de volgende proef met dezelfde waarden begint.
    matrix[row][column] = original

    return (lossPlus - lossMin) / (2 * h)
}

// Een helling per cel, op dezelfde rij en kolom als het gewicht.
private fun slopes(matrix: Array<DoubleArray>, pairs: List<Pair<Int, Int>>): Array<DoubleArray> =
    Array(matrix.size) { row ->
        DoubleArray(matrix[row].size) { column -> slope(matrix, row, column, pairs) }
    }

// Hellingen voor E en W, in dezelfde vorm als de matrices zelf.
private class Slopes(val embedding: Array<DoubleArray>, val output: Array<DoubleArray>)

// Een matrix vol nullen met dezelfde vorm als het voorbeeld.
private fun zerosLike(matrix: Array<DoubleArray>): Array<DoubleArray> =
    Array(matrix.size) { row -> DoubleArray(matrix[row].size) }

// K4: bereken de hellingen rechtstreeks uit de voorspelling (backpropagation).
// Het resultaat is het gemiddelde over alle paren, net als de loss.
private fun calculatedSlopes(pairs: List<Pair<Int, Int>>): Slopes {
    val embeddingSlopes = zerosLike(embeddingWeights)
    val outputSlopes = zerosLike(outputWeights)

    for ((inputId, targetId) in pairs) {
        // Signaal: de kansen, met 1 eraf bij het juiste vervolg.
        val signal = softmax(forward(inputId))
        signal[targetId] -= 1.0

        val embedding = embeddingWeights[inputId]

        // W: embeddingwaarde van de rij maal signaal van de kolom.
        for (row in outputWeights.indices) {
            for (column in signal.indices) {
                outputSlopes[row][column] += embedding[row] * signal[column] / pairs.size
            }
        }

        // E: alleen de rij van het invoertoken.
        for (position in embedding.indices) {
            val sum = signal.indices.sumOf { column -> outputWeights[position][column] * signal[column] }
            embeddingSlopes[inputId][position] += sum / pairs.size
        }
    }

    return Slopes(embeddingSlopes, outputSlopes)
}

// Past iedere cel aan tegen de helling in.
private fun update(matrix: Array<DoubleArray>, slopes: Array<DoubleArray>, learningRate: Double) {
    matrix.forEachIndexed { row, weights ->
        weights.indices.forEach { column ->
            weights[column] -= learningRate * slopes[row][column]
        }
    }
}

// Print per cel beide waarden en hun verschil, en stopt bij een te groot verschil.
private fun compareSlopes(name: String, k3: Array<DoubleArray>, k4: Array<DoubleArray>) {
    for (row in k3.indices) {
        for (column in k3[row].indices) {
            val difference = abs(k3[row][column] - k4[row][column])
            println("$name[$row][$column]: K3 ${k3[row][column]}, K4 ${k4[row][column]}, verschil $difference")
            check(difference < 0.000001) { "Helling verschilt op $name[$row][$column]" }
        }
    }
}

private fun copyOf(matrix: Array<DoubleArray>): Array<DoubleArray> =
    Array(matrix.size) { row -> matrix[row].copyOf() }

// Eén trainingsstap: eerst alle acht hellingen meten, daarna pas bijstellen.
private fun trainingStep(pairs: List<Pair<Int, Int>>) {
    println("Loss voor de update: ${averageLoss(pairs)}")

    val embeddingSlopes = slopes(embeddingWeights, pairs)
    val outputSlopes = slopes(outputWeights, pairs)
    // K4: dezelfde hellingen, nu berekend. De gewichten mogen daarbij niet veranderen.
    val embeddingBefore = copyOf(embeddingWeights)
    val outputBefore = copyOf(outputWeights)
    val calculated = calculatedSlopes(pairs)
    check(embeddingWeights.contentDeepEquals(embeddingBefore)) { "K4 heeft E gewijzigd" }
    check(outputWeights.contentDeepEquals(outputBefore)) { "K4 heeft W gewijzigd" }

    compareSlopes("E", embeddingSlopes, calculated.embedding)
    compareSlopes("W", outputSlopes, calculated.output)
    println("Alle acht verschillen zijn kleiner dan 0,000001.")

    update(embeddingWeights, embeddingSlopes, learningRate = 0.1)
    update(outputWeights, outputSlopes, learningRate = 0.1)

    println("Loss na de update: ${averageLoss(pairs)}")
}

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
    val modelLoss = averageLoss(pairs)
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

    // K3p: als laatste, want deze stap verandert de gewichten.
    trainingStep(pairs)
}
