package nl.robbertvdzon.hkh.zoek.testset

import nl.robbertvdzon.hkh.zoek.Document

// Een proefset: per soort bronmateriaal de gekozen documenten. Een document staat in precies één soort.
data class TestSet(val categories: Map<String, List<Document>>) {
    val documents: List<Document> get() = categories.values.flatten()
}

interface TestSetSelector {
    // Kiest uit het hele archief. De keuze is deterministisch: dezelfde invoer geeft dezelfde proefset.
    fun select(archive: List<Document>): TestSet
}
