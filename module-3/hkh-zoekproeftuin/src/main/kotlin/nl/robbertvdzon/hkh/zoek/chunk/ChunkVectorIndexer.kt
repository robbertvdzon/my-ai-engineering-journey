package nl.robbertvdzon.hkh.zoek.chunk

import nl.robbertvdzon.hkh.zoek.Document

// Wat een indexeerronde voor één variant heeft gedaan.
data class ChunkIndexReport(
    val documents: Int,
    // Documenten die in meer dan één fragment zijn gesplitst.
    val splitDocuments: Int,
    val chunks: Int,
    // Nieuw of gewijzigd: hiervoor is een vector berekend. De rest is hergebruikt.
    val embedded: Int,
    val embedSeconds: Double,
    // Grootte van de opgeslagen vectoren en fragmentteksten van deze variant.
    val storageBytes: Long,
)

interface ChunkVectorIndexer {
    // De variant is de naam waaronder de fragmenten staan, bijvoorbeeld "w100o25".
    fun build(schema: String, variant: String, documents: List<Document>, chunkSize: Int, overlap: Int): ChunkIndexReport

    // Voor fragmenten die niet uit het artikel zelf komen, zoals een samenvatting of een feit: de aanroeper levert ze kant en klaar.
    // `documents` is het aantal documenten waaruit ze komen (voor het rapport).
    fun buildFromChunks(schema: String, variant: String, documents: Int, chunks: List<DocumentChunk>): ChunkIndexReport
}
