package nl.robbertvdzon.tiktak

private val vocabulary = mapOf("tik" to 0, "tak" to 1)

private val embeddingWeights = arrayOf(
    doubleArrayOf(1.0, 0.5),
    doubleArrayOf(0.5, 1.0),
)

private val outputWeights = arrayOf(
    doubleArrayOf(-1.0, 1.0),
    doubleArrayOf(1.0, -1.0),
)

private fun tokenize(text: String): IntArray {
    TODO("K1p: zet de tekst met de woordenschat om naar token-ID's")
}

private fun trainingPairs(tokenIds: IntArray): List<Pair<Int, Int>> {
    TODO("K1p: maak per aangrenzend paar een invoer-ID en een doel-ID")
}

private fun forward(id: Int): DoubleArray {
    TODO("K1p: bereken de scores voor tik en tak met E en W")
}

fun main() {
    val tokenIds = tokenize("tik tak tik")
    println("Tokens: ${tokenIds.contentToString()}")
    println("Trainingsparen: ${trainingPairs(tokenIds)}")
    println("Scores na tik: ${forward(0).contentToString()}")
    println("Scores na tak: ${forward(1).contentToString()}")
}
