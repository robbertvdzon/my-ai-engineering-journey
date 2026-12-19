package nl.robbertvdzon.tiktak

import java.io.File
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.random.Random

private val vocabulary = mapOf("tik" to 0, "tak" to 1)

private val embeddingWeights = arrayOf(
    doubleArrayOf(1.0, 0.5),
    doubleArrayOf(0.5, 1.0),
)

private val outputWeights: Array<DoubleArray> = arrayOf(
    doubleArrayOf(-1.0, 1.0),
    doubleArrayOf(1.0, -1.0),
)

// E en W samen, zodat dezelfde functies ook met andere matrices werken.
private class Model(val embedding: Array<DoubleArray>, val output: Array<DoubleArray>)

// De met de hand gekozen gewichten van K1 tot en met K4.
private val handModel = Model(embeddingWeights, outputWeights)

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
private fun forward(id: Int, model: Model = handModel): DoubleArray {
    val embedding = model.embedding[id]
    return DoubleArray(vocabulary.size) { nextWordId ->
        embedding.indices.sumOf { position ->
            embedding[position] * model.output[position][nextWordId]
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
private fun generate(startId: Int, newTokenCount: Int, model: Model = handModel): IntArray {
    var currentId = startId

    return IntArray(newTokenCount) {
        currentId = mostLikely(forward(currentId, model))
        currentId
    }
}

// Hoe minder kans op het juiste token, hoe hoger de loss.
private fun loss(probabilities: DoubleArray, targetId: Int): Double =
    -ln(probabilities[targetId])

// Gemiddelde loss over de paren, met de gewichten die nu in E en W staan.
private fun averageLoss(pairs: List<Pair<Int, Int>>, model: Model = handModel): Double =
    pairs.map { (inputId, targetId) -> loss(softmax(forward(inputId, model)), targetId) }.average()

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
private fun calculatedSlopes(pairs: List<Pair<Int, Int>>, model: Model = handModel): Slopes {
    val embeddingSlopes = zerosLike(model.embedding)
    val outputSlopes = zerosLike(model.output)

    for ((inputId, targetId) in pairs) {
        // Signaal: de kansen, met 1 eraf bij het juiste vervolg.
        val signal = softmax(forward(inputId, model))
        signal[targetId] -= 1.0

        val embedding = model.embedding[inputId]

        // W: embeddingwaarde van de rij maal signaal van de kolom.
        for (row in model.output.indices) {
            for (column in signal.indices) {
                outputSlopes[row][column] += embedding[row] * signal[column] / pairs.size
            }
        }

        // E: alleen de rij van het invoertoken.
        for (position in embedding.indices) {
            val sum = signal.indices.sumOf { column -> model.output[position][column] * signal[column] }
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

private const val EPOCHS = 1000
private const val LEARNING_RATE = 0.1

// Een matrix met kleine willekeurige waarden tussen -0,1 en +0,1.
private fun randomMatrix(rows: Int, columns: Int, random: Random): Array<DoubleArray> =
    Array(rows) { DoubleArray(columns) { random.nextDouble(-0.1, 0.1) } }

private fun randomModel(inputCount: Int, width: Int, random: Random): Model =
    Model(
        embedding = randomMatrix(inputCount, width, random),
        output = randomMatrix(width, vocabulary.size, random),
    )

// Per epoch eerst alle hellingen berekenen, daarna pas beide matrices aanpassen.
private fun train(model: Model, examples: List<Pair<Int, Int>>) {
    repeat(EPOCHS) {
        val slopes = calculatedSlopes(examples, model)
        update(model.embedding, slopes.embedding, LEARNING_RATE)
        update(model.output, slopes.output, LEARNING_RATE)
    }
}

// Opslaan als tekst: een regel per rij, een lege regel tussen E en W.
private fun save(model: Model, file: File) {
    fun text(matrix: Array<DoubleArray>) = matrix.joinToString("\n") { it.joinToString(",") }

    file.parentFile.mkdirs()
    file.writeText(text(model.embedding) + "\n\n" + text(model.output))
}

private fun load(file: File): Model {
    fun matrix(text: String) =
        text.lines().map { line -> line.split(",").map(String::toDouble).toDoubleArray() }.toTypedArray()

    val (embedding, output) = file.readText().split("\n\n")
    return Model(matrix(embedding), matrix(output))
}

private fun printMeasurements(moment: String, model: Model, pairs: List<Pair<Int, Int>>) {
    val tik = vocabulary.getValue("tik")
    val tak = vocabulary.getValue("tak")

    println("$moment de training:")
    println("  Gemiddelde loss: ${averageLoss(pairs, model)}")
    println("  Kans op tak na tik: ${softmax(forward(tik, model))[tak]}")
    println("  Kans op tik na tak: ${softmax(forward(tak, model))[tik]}")
}

// Deel 1: het afwisselende patroon leren vanaf willekeurige gewichten.
private fun learnAlternating() {
    println("\nK5 deel 1: trainen op tik tak tik")
    val pairs = trainingPairs(tokenize("tik tak tik"))
    val model = randomModel(inputCount = 2, width = 2, random = Random(42))

    printMeasurements("Voor", model, pairs)
    train(model, pairs)
    printMeasurements("Na", model, pairs)

    val file = File("target/tik-tak-weights.txt")
    save(model, file)
    val loaded = load(file)

    for (id in vocabulary.values) {
        check(forward(id, model).contentEquals(forward(id, loaded))) { "Scores verschillen na herladen" }
    }
    println("Scores na herladen zijn gelijk (${file.path}).")

    val generated = generate(vocabulary.getValue("tik"), newTokenCount = 6, model = loaded)
    println("Zes nieuwe tokens vanaf tik: ${generated.contentToString()}")
}

private fun report(
    name: String,
    model: Model,
    examples: List<Pair<Int, Int>>,
    inputNames: List<String>,
) {
    println("\n$name")
    println("  Loss voor training: ${averageLoss(examples, model)}")
    train(model, examples)
    println("  Loss na training: ${averageLoss(examples, model)}")

    val words = vocabulary.keys.toList()
    inputNames.forEachIndexed { inputId, inputName ->
        val probabilities = softmax(forward(inputId, model))
        println(
            "  Na $inputName: kies ${words[mostLikely(probabilities)]} " +
                "(kans tik ${"%.3f".format(probabilities[0])}, tak ${"%.3f".format(probabilities[1])})"
        )
    }
}

// Deel 2: helpt meer gewichten, of meer context?
private fun compareContext() {
    println("\nK5 deel 2: tik tik tak tak tik tik tak tak tik tik")
    val windows = tokenize("tik tik tak tak tik tik tak tak tik tik").toList().windowed(3)

    // Beide varianten voorspellen hetzelfde derde token.
    val oneToken = windows.map { (_, second, target) -> second to target }
    // Twee tokens samen als een paar-ID: 0 = tik tik, 1 = tik tak, 2 = tak tik, 3 = tak tak.
    val twoTokens = windows.map { (first, second, target) -> first * 2 + second to target }

    report(
        "Breed, een token context (E 2x32, W 32x2)",
        randomModel(inputCount = 2, width = 32, random = Random(42)),
        oneToken,
        listOf("tik", "tak"),
    )
    report(
        "Klein, twee tokens context (E 4x2, W 2x2)",
        randomModel(inputCount = 4, width = 2, random = Random(42)),
        twoTokens,
        listOf("tik tik", "tik tak", "tak tik", "tak tak"),
    )
}

private fun runK5() {
    learnAlternating()
    compareContext()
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

    // K5: werkt met eigen, willekeurige matrices.
    runK5()
}
