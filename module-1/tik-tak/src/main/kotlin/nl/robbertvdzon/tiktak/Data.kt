package nl.robbertvdzon.tiktak

// De woorden die het model kent. Het ID van een woord is zijn positie in deze lijst.
val words = listOf("tik", "tak")

// Een trainingsvoorbeeld: bij deze invoer hoort dit woord.
data class Example(val inputId: Int, val targetId: Int)

// "tik tak" wordt [0, 1].
fun tokenize(text: String): List<Int> =
    text.split(" ").map { word ->
        val id = words.indexOf(word)
        require(id >= 0) { "Onbekend woord: $word" }
        id
    }

// Een token context: ieder token voorspelt het token erna.
fun nextTokenExamples(tokens: List<Int>): List<Example> =
    tokens.zipWithNext { current, next -> Example(current, next) }

// Een token context, met dezelfde doelen als twoTokenExamples:
// van ieder drietal voorspelt het tweede token het derde.
fun secondTokenExamples(tokens: List<Int>): List<Example> =
    tokens.windowed(3).map { (_, second, third) -> Example(second, third) }

// Twee tokens context: van ieder drietal voorspellen de eerste twee samen het derde.
fun twoTokenExamples(tokens: List<Int>): List<Example> =
    tokens.windowed(3).map { (first, second, third) -> Example(pairId(first, second), third) }

// Twee tokens als een invoer-ID: 0 = tik tik, 1 = tik tak, 2 = tak tik, 3 = tak tak.
private fun pairId(first: Int, second: Int): Int = first * words.size + second

// Het omgekeerde van pairId, als leesbare tekst.
fun pairName(pairId: Int): String = "${words[pairId / words.size]} ${words[pairId % words.size]}"
