package nl.robbertvdzon.llm.transformer.impl

import nl.robbertvdzon.llm.common.Matrix
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Een matrix in de berekening, met ruimte voor de helling van ieder getal.
internal class Node(val value: Matrix) {
    val rows = value.size
    val columns = value[0].size
    val slope: Matrix = matrix(rows, columns)
}

internal fun matrix(rows: Int, columns: Int): Matrix = Array(rows) { DoubleArray(columns) }

private const val EPSILON = 1e-6
private const val ROPE_BASE = 10000.0

// Onthoudt bij iedere rekenstap hoe de helling terug moet. backward() loopt ze van achter naar voren af.
internal class Tape {
    private val steps = mutableListOf<() -> Unit>()

    fun backward() = steps.asReversed().forEach { it() }

    // Voor ieder ID de bijbehorende rij.
    fun lookup(table: Node, ids: List<Int>): Node {
        val out = Node(Array(ids.size) { table.value[ids[it]].copyOf() })
        steps += {
            ids.forEachIndexed { row, id ->
                for (j in 0 until out.columns) table.slope[id][j] += out.slope[row][j]
            }
        }
        return out
    }

    fun times(a: Node, b: Node): Node {
        val out = Node(matrix(a.rows, b.columns))
        for (i in 0 until a.rows) for (k in 0 until a.columns) for (j in 0 until b.columns) {
            out.value[i][j] += a.value[i][k] * b.value[k][j]
        }
        steps += {
            for (i in 0 until a.rows) for (k in 0 until a.columns) for (j in 0 until b.columns) {
                a.slope[i][k] += out.slope[i][j] * b.value[k][j]
                b.slope[k][j] += out.slope[i][j] * a.value[i][k]
            }
        }
        return out
    }

    fun plus(a: Node, b: Node): Node {
        val out = Node(Array(a.rows) { i -> DoubleArray(a.columns) { j -> a.value[i][j] + b.value[i][j] } })
        steps += {
            for (i in 0 until a.rows) for (j in 0 until a.columns) {
                a.slope[i][j] += out.slope[i][j]
                b.slope[i][j] += out.slope[i][j]
            }
        }
        return out
    }

    fun relu(a: Node): Node {
        val out = Node(Array(a.rows) { i -> DoubleArray(a.columns) { j -> max(0.0, a.value[i][j]) } })
        steps += {
            for (i in 0 until a.rows) for (j in 0 until a.columns) {
                if (a.value[i][j] > 0) a.slope[i][j] += out.slope[i][j]
            }
        }
        return out
    }

    // Deelt iedere rij door haar gemiddelde grootte en vermenigvuldigt met een geleerde versterking.
    fun rmsNorm(a: Node, gain: Node): Node {
        val scale = DoubleArray(a.rows) { i -> 1.0 / sqrt(a.value[i].sumOf { it * it } / a.columns + EPSILON) }
        val out = Node(Array(a.rows) { i -> DoubleArray(a.columns) { j -> a.value[i][j] * scale[i] * gain.value[0][j] } })
        steps += {
            for (i in 0 until a.rows) {
                var shared = 0.0
                for (j in 0 until a.columns) shared += out.slope[i][j] * gain.value[0][j] * a.value[i][j]
                for (j in 0 until a.columns) {
                    a.slope[i][j] += out.slope[i][j] * gain.value[0][j] * scale[i] -
                        a.value[i][j] * scale[i].pow(3) / a.columns * shared
                    gain.slope[0][j] += out.slope[i][j] * a.value[i][j] * scale[i]
                }
            }
        }
        return out
    }

    // RoPE: draait ieder paar getallen met een hoek die van de positie afhangt.
    fun rope(a: Node): Node {
        fun angle(position: Int, pair: Int) = position / ROPE_BASE.pow(2.0 * pair / a.columns)

        val out = Node(matrix(a.rows, a.columns))
        for (p in 0 until a.rows) for (pair in 0 until a.columns / 2) {
            val (c, s) = cos(angle(p, pair)) to sin(angle(p, pair))
            val x = a.value[p][2 * pair]
            val y = a.value[p][2 * pair + 1]
            out.value[p][2 * pair] = c * x - s * y
            out.value[p][2 * pair + 1] = s * x + c * y
        }
        steps += {
            // De helling draait dezelfde hoek terug.
            for (p in 0 until a.rows) for (pair in 0 until a.columns / 2) {
                val (c, s) = cos(angle(p, pair)) to sin(angle(p, pair))
                val x = out.slope[p][2 * pair]
                val y = out.slope[p][2 * pair + 1]
                a.slope[p][2 * pair] += c * x + s * y
                a.slope[p][2 * pair + 1] += -s * x + c * y
            }
        }
        return out
    }

    // Causale attention: positie i kijkt alleen naar posities 0 tot en met i.
    fun attention(queries: Node, keys: Node, values: Node): Node {
        val size = queries.rows
        val width = queries.columns
        val factor = 1.0 / sqrt(width.toDouble())

        // Rechts van de diagonaal blijft het gewicht 0: die posities doen niet mee in de softmax.
        val weights = Array(size) { i ->
            val scores = DoubleArray(i + 1) { j -> (0 until width).sumOf { queries.value[i][it] * keys.value[j][it] } * factor }
            softmax(scores).copyOf(size)
        }
        val out = Node(matrix(size, values.columns))
        for (i in 0 until size) for (j in 0..i) for (v in 0 until values.columns) {
            out.value[i][v] += weights[i][j] * values.value[j][v]
        }
        steps += {
            for (i in 0 until size) {
                val weightSlope = DoubleArray(i + 1) { j ->
                    (0 until values.columns).sumOf { out.slope[i][it] * values.value[j][it] }
                }
                val mean = (0..i).sumOf { weights[i][it] * weightSlope[it] }
                for (j in 0..i) {
                    for (v in 0 until values.columns) values.slope[j][v] += out.slope[i][v] * weights[i][j]

                    val scoreSlope = weights[i][j] * (weightSlope[j] - mean) * factor
                    for (d in 0 until width) {
                        queries.slope[i][d] += scoreSlope * keys.value[j][d]
                        keys.slope[j][d] += scoreSlope * queries.value[i][d]
                    }
                }
            }
        }
        return out
    }

    // De straf van een reeks, gedeeld door het totaal aantal posities van de hele batch.
    fun crossEntropy(scores: Node, targetIds: List<Int>, totalCount: Int): Double {
        val probabilities = Array(scores.rows) { softmax(scores.value[it]) }
        steps += {
            for (i in 0 until scores.rows) for (j in 0 until scores.columns) {
                val target = if (j == targetIds[i]) 1.0 else 0.0
                scores.slope[i][j] += (probabilities[i][j] - target) / totalCount
            }
        }
        return targetIds.indices.sumOf { -ln(probabilities[it][targetIds[it]]) } / totalCount
    }
}

internal fun softmax(scores: DoubleArray): DoubleArray {
    val highest = scores.max()
    val powers = DoubleArray(scores.size) { exp(scores[it] - highest) }
    val total = powers.sum()
    return DoubleArray(scores.size) { powers[it] / total }
}
