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

// Score per mogelijk volgend woord: de embedding (rij van E) maal W.
private fun forward(id: Int): DoubleArray {
    val embedding = embeddingWeights[id]
    return DoubleArray(vocabulary.size) { nextWordId ->
        embedding.indices.sumOf { position ->
            embedding[position] * outputWeights[position][nextWordId]
        }
    }
}

fun main() {
    val tokenIds = tokenize("tik tak tik")
    println("Tokens: ${tokenIds.contentToString()}")
    println("Trainingsparen: ${trainingPairs(tokenIds)}")
    println("Scores na tik: ${forward(0).contentToString()}")
    println("Scores na tak: ${forward(1).contentToString()}")
}
