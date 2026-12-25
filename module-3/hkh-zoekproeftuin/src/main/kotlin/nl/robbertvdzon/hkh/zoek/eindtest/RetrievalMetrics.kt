package nl.robbertvdzon.hkh.zoek.eindtest

import kotlin.math.ln

// Binaire relevantie: een resultaat is goed als het een vereiste bron is.
data class RetrievalScore(val recallAt10: Double, val precisionAt10: Double, val ndcgAt10: Double, val firstIsRelevant: Boolean, val reciprocalRank: Double)

fun scoreRetrieval(requiredIds: List<String>, rankedIds: List<String>): RetrievalScore {
    val top = rankedIds.take(10)
    val relevant = top.map { it in requiredIds }
    val dcg = relevant.mapIndexed { i, hit -> if (hit) 1.0 / (ln(i + 2.0) / ln(2.0)) else 0.0 }.sum()
    val ideal = (0 until minOf(requiredIds.size, 10)).sumOf { 1.0 / (ln(it + 2.0) / ln(2.0)) }
    val firstRank = rankedIds.indexOfFirst { it in requiredIds }
    return RetrievalScore(
        recallAt10 = requiredIds.count { it in top }.toDouble() / requiredIds.size,
        precisionAt10 = relevant.count { it }.toDouble() / 10,
        ndcgAt10 = if (ideal == 0.0) 0.0 else dcg / ideal,
        firstIsRelevant = relevant.firstOrNull() == true,
        reciprocalRank = if (firstRank < 0) 0.0 else 1.0 / (firstRank + 1),
    )
}
