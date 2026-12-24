package nl.robbertvdzon.hkh.zoek.benchmark.impl

import nl.robbertvdzon.hkh.zoek.MeasuredSearchEngine
import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.benchmark.Benchmark
import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion

private const val NANOS_PER_MS = 1_000_000.0

class BenchmarkService : Benchmark {

    override fun run(engine: SearchEngine, questions: List<ReferenceQuestion>): List<QuestionReport> {
        // Een eerste ronde zonder meting, zodat het opwarmen van de JVM de eerste vraag niet vertekent.
        questions.forEach { engine.search(it.query) }

        return questions.map { question ->
            val start = System.nanoTime()
            val results = engine.search(question.query)
            val elapsed = System.nanoTime() - start
            val steps = (engine as? MeasuredSearchEngine)?.lastStepTimingsMs.orEmpty()
            QuestionReport(question, results, elapsed / NANOS_PER_MS, steps)
        }
    }
}
