package nl.robbertvdzon.hkh.zoek.testset

import nl.robbertvdzon.hkh.zoek.Document

// Een document van de proefset met de soort bronmateriaal waartoe het hoort.
data class ProefsetEntry(val category: String, val document: Document)

// Leest de proefset (bronmateriaal/proefset.txt) en voegt de fictieve R1-bronnen F1–F4 toe als controle.
interface ProefsetLoader {
    fun load(): List<ProefsetEntry>
}
