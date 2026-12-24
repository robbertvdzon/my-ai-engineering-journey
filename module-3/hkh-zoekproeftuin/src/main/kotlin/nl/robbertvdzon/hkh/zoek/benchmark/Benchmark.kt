package nl.robbertvdzon.hkh.zoek.benchmark

import nl.robbertvdzon.hkh.zoek.SearchEngine

// Laat een zoekmotor alle referentievragen beantwoorden en meet daarbij.
interface Benchmark {
    fun run(engine: SearchEngine, questions: List<ReferenceQuestion>): List<QuestionReport>
}
