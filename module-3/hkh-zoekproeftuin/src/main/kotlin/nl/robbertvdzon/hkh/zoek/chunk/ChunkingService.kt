package nl.robbertvdzon.hkh.zoek.chunk

import nl.robbertvdzon.hkh.zoek.Document

// Verdeelt een document in fragmenten. De eenheid van chunkSize en overlap is een woord.
interface ChunkingService {
    // overlap: hoeveel woorden aan het eind van een fragment aan het begin van het volgende terugkomen.
    // Een document dat in één fragment past, geeft één fragment met de hele tekst.
    fun chunk(document: Document, chunkSize: Int, overlap: Int): List<DocumentChunk>
}
