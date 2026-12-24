package nl.robbertvdzon.hkh.zoek.chunk.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.chunk.ChunkingService
import nl.robbertvdzon.hkh.zoek.chunk.DocumentChunk

private val WORD = Regex("\\S+")

// Splitst op woorden (stukken tekst tussen witruimte), zonder tokenizer van een model.
// Een fragment is een stuk van de originele tekst, dus regeleinden en leestekens blijven zoals ze waren.
class WordChunkingService : ChunkingService {

    override fun chunk(document: Document, chunkSize: Int, overlap: Int): List<DocumentChunk> {
        require(chunkSize > 0) { "chunkSize moet groter dan 0 zijn" }
        require(overlap in 0 until chunkSize) { "overlap moet tussen 0 en chunkSize liggen (kreeg $overlap bij $chunkSize)" }

        val words = WORD.findAll(document.tekst).map { it.range }.toList()
        if (words.size <= chunkSize) return listOf(DocumentChunk(document.id, 0, document.tekst))

        val step = chunkSize - overlap
        val chunks = mutableListOf<DocumentChunk>()
        var start = 0
        while (true) {
            val end = minOf(start + chunkSize, words.size)
            val text = document.tekst.substring(words[start].first, words[end - 1].last + 1)
            chunks += DocumentChunk(document.id, chunks.size, text)
            // Stoppen zodra het laatste woord erin zit: anders ontstaat een eind-fragment dat alleen overlap bevat.
            if (end == words.size) break
            start += step
        }
        return chunks
    }
}
