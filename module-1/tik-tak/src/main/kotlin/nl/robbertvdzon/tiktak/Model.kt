package nl.robbertvdzon.tiktak

import java.io.File
import kotlin.math.exp
import kotlin.math.ln
import kotlin.random.Random

// Een tabel met getallen: matrix[rij][kolom].
typealias Matrix = Array<DoubleArray>

// De afmetingen van een model.
data class ModelConfig(
    val inputCount: Int,               // aantal mogelijke invoeren
    val embeddingWidth: Int,           // aantal getallen waarmee een invoer beschreven wordt
    val outputCount: Int = words.size, // aantal mogelijke antwoorden
)

// Het model bestaat uit twee tabellen met gewichten:
//   embedding (E): inputCount rijen x embeddingWidth kolommen
//   output    (W): embeddingWidth rijen x outputCount kolommen
class Model(val embedding: Matrix, val output: Matrix) {

    val inputCount = embedding.size
    private val outputCount = output.first().size

    // Een score per mogelijk antwoord: de rij van E bij deze invoer, maal W.
    fun scores(inputId: Int): DoubleArray {
        val inputEmbedding = embedding[inputId]

        return DoubleArray(outputCount) { outputId ->
            inputEmbedding.indices.sumOf { position ->
                inputEmbedding[position] * output[position][outputId]
            }
        }
    }

    // De kans op ieder antwoord.
    fun probabilities(inputId: Int): DoubleArray = softmax(scores(inputId))

    // Het antwoord met de hoogste score.
    fun predict(inputId: Int): Int {
        val scores = scores(inputId)
        return scores.indices.maxBy { scores[it] }
    }

    // De gemiddelde straf over de voorbeelden: hoe lager, hoe beter.
    fun averageLoss(examples: List<Example>): Double =
        examples.map { loss(probabilities(it.inputId), it.targetId) }.average()

    // Gebruikt iedere voorspelling als invoer voor de volgende. Alleen voor een token context.
    fun generate(startId: Int, count: Int): List<Int> =
        generateSequence(predict(startId)) { predict(it) }.take(count).toList()

    // Opslaan als tekst: een regel per rij, een lege regel tussen E en W.
    fun save(file: File) {
        fun toText(matrix: Matrix) = matrix.joinToString("\n") { row -> row.joinToString(",") }

        file.parentFile.mkdirs()
        file.writeText(toText(embedding) + "\n\n" + toText(output))
    }

    companion object {
        // Een nieuw model met kleine willekeurige gewichten tussen -0,1 en +0,1.
        fun random(config: ModelConfig, seed: Int): Model {
            val random = Random(seed)
            fun randomMatrix(rows: Int, columns: Int): Matrix =
                Array(rows) { DoubleArray(columns) { random.nextDouble(-0.1, 0.1) } }

            return Model(
                embedding = randomMatrix(config.inputCount, config.embeddingWidth),
                output = randomMatrix(config.embeddingWidth, config.outputCount),
            )
        }

        fun load(file: File): Model {
            fun toMatrix(text: String): Matrix =
                text.lines()
                    .map { line -> line.split(",").map(String::toDouble).toDoubleArray() }
                    .toTypedArray()

            val (embedding, output) = file.readText().split("\n\n")
            return Model(toMatrix(embedding), toMatrix(output))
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

// Hoe minder kans op het juiste antwoord, hoe hoger de straf.
private fun loss(probabilities: DoubleArray, targetId: Int): Double =
    -ln(probabilities[targetId])
