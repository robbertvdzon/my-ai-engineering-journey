package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.benchmark.Benchmark
import nl.robbertvdzon.hkh.zoek.benchmark.impl.BenchmarkService
import nl.robbertvdzon.hkh.zoek.benchmark.impl.ReportPrinter
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.testdata.fictionalDocuments
import nl.robbertvdzon.hkh.zoek.testdata.referenceQuestions

// Draait de benchmark op de nulmeting. Een andere zoekmotor testen: vervang alleen de regel met `engine`.
fun main() {
    val engine: SearchEngine = KeywordSearchEngine(fictionalDocuments)
    val benchmark: Benchmark = BenchmarkService()

    val reports = benchmark.run(engine, referenceQuestions)
    println(ReportPrinter().format(reports))
}
