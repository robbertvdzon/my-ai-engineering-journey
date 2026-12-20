package nl.robbertvdzon.llm.tokenizer

// Een trainingsvenster: op iedere positie is het doel het token dat erna komt.
data class ContextWindow(val inputIds: List<Int>, val targetIds: List<Int>)

interface WindowBuilder {
    // Alle vensters uit EEN reeks, zodat een venster nooit over twee reeksen loopt.
    fun windows(tokenIds: List<Int>, contextLength: Int): List<ContextWindow>
}
