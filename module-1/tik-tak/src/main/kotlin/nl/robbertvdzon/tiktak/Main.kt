package nl.robbertvdzon.tiktak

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

// Berekent voor één invoertoken een score per woord uit de woordenschat.
// Hoe hoger de score, hoe sterker het model dat woord als volgende verwacht.
private fun forward(id: Int): DoubleArray {
    // Stap 1: zoek de embedding van het invoertoken op.
    // Dat is de rij van E die bij dit token-ID hoort.
    // Voor "tik" (ID 0) is dat [1.0, 0.5].
    val embedding: DoubleArray = embeddingWeights[id]

    // Stap 2: maak een lege lijst met scores, één plek per woord.
    val scores = DoubleArray(vocabulary.size)

    // Stap 3: bereken de score van ieder mogelijk volgend woord.
    // De waarde (_) is nog 0.0 en hebben we niet nodig, alleen de positie.
    scores.forEachIndexed { nextWordId, _ ->
        var score = 0.0

        // Loop langs alle getallen van de embedding, met hun positie.
        embedding.forEachIndexed { position, embeddingValue ->
            // Het bijbehorende gewicht uit W.
            // De rij is de positie in de embedding, de kolom is het volgende woord.
            val weight: Double = outputWeights[position][nextWordId]

            // Vermenigvuldig die twee en tel het op bij de score.
            val contribution: Double = embeddingValue * weight
            score += contribution
        }

        // Bewaar de score van dit woord.
        scores[nextWordId] = score
    }

    // Stap 4: geef de scores van alle woorden terug.
    return scores
}

fun main() {
    val tokenIds = tokenize("tik tak tik")
    println("Tokens: ${tokenIds.contentToString()}")
    println("Trainingsparen: ${trainingPairs(tokenIds)}")
    println("Scores na tik: ${forward(0).contentToString()}")
    println("Scores na tak: ${forward(1).contentToString()}")
}
