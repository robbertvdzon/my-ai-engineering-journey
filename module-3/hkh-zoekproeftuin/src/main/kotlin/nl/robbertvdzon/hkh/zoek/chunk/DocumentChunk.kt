package nl.robbertvdzon.hkh.zoek.chunk

// Een fragment van een document. Het volgnummer begint bij 0.
data class DocumentChunk(
    val documentId: String,
    val chunkIndex: Int,
    val tekst: String,
)
