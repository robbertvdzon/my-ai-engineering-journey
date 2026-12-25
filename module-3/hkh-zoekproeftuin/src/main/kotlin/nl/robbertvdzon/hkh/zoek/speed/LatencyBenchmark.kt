package nl.robbertvdzon.hkh.zoek.speed

import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion

// Kwaliteit en snelheid van één zoekmachine op een vragenlijst. De tijd is per zoekactie gemeten over `repeats` herhalingen
// (na een opwarmronde); de kwaliteit komt uit de laatste herhaling.
data class EngineMeasurement(
    val name: String,
    val recallAt10: Double,
    val precisionAt10: Double,
    val hitAt1: Double,
    val meanMs: Double,
    val p95Ms: Double,
    val resultsPerQuestion: List<List<SearchResult>>,
    val millisPerQuestion: List<Double>,
)

fun measureEngine(name: String, questions: List<ReferenceQuestion>, repeats: Int = 3, search: (ReferenceQuestion) -> List<SearchResult>): EngineMeasurement {
    questions.take(8).forEach { search(it) }
    val times = questions.map { mutableListOf<Double>() }
    var last: List<List<SearchResult>> = emptyList()
    repeat(repeats) {
        last = questions.mapIndexed { i, q ->
            val start = System.nanoTime()
            val r = search(q)
            times[i] += (System.nanoTime() - start) / 1_000_000.0
            r
        }
    }
    val all = times.flatten().sorted()
    fun top(i: Int, k: Int) = last[i].take(k).map { it.document.id }
    val recall = questions.indices.map { i -> questions[i].requiredSourceIds.count { it in top(i, 10) }.toDouble() / questions[i].requiredSourceIds.size }.average()
    val precision = questions.indices.map { i -> top(i, 10).let { t -> if (t.isEmpty()) 0.0 else t.count { it in questions[i].requiredSourceIds }.toDouble() / 10 } }.average()
    val hit1 = questions.indices.map { i -> if (top(i, 1).firstOrNull() in questions[i].requiredSourceIds) 1.0 else 0.0 }.average()
    return EngineMeasurement(name, recall, precision, hit1, all.average(), all[(all.size * 0.95).toInt().coerceAtMost(all.size - 1)], last, times.map { it.average() })
}
