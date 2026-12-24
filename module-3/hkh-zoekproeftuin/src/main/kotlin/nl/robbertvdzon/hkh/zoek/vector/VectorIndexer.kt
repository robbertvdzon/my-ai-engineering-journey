package nl.robbertvdzon.hkh.zoek.vector

import nl.robbertvdzon.hkh.zoek.Document

// Wat een indexeerronde heeft gedaan.
data class VectorIndexReport(
    // Nieuw of gewijzigd: hiervoor is een vector berekend.
    val embedded: Int,
    // Ongewijzigd: de bewaarde vector is hergebruikt.
    val reused: Int,
    val embedSeconds: Double,
)

// Bewaart per document een vector in de database, zodat hij maar één keer berekend hoeft te worden.
interface VectorIndexer {
    // Berekent alleen vectoren voor documenten die nieuw zijn of waarvan de tekst veranderd is.
    fun build(schema: String, documents: List<Document>): VectorIndexReport
}
