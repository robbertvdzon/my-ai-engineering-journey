package nl.robbertvdzon.hkh.zoek.chunk.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.chunk.ChunkIndexReport
import nl.robbertvdzon.hkh.zoek.chunk.ChunkVectorIndexer
import nl.robbertvdzon.hkh.zoek.chunk.ChunkingService
import nl.robbertvdzon.hkh.zoek.chunk.DocumentChunk
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import nl.robbertvdzon.hkh.zoek.vector.impl.toVectorLiteral
import java.security.MessageDigest

private const val NANOS_PER_SECOND = 1_000_000_000.0

// Eén tabel voor alle varianten en modellen. De sleutel is (variant, model, document, volgnummer).
// Net als bij de documentvectoren: een fragment met dezelfde tekst krijgt geen nieuwe vector.
class PostgresChunkVectorIndexer(
    private val database: Database,
    private val embeddingService: EmbeddingService,
    private val chunkingService: ChunkingService,
) : ChunkVectorIndexer {

    override fun build(schema: String, variant: String, documents: List<Document>, chunkSize: Int, overlap: Int): ChunkIndexReport {
        val chunks = documents.flatMap { chunkingService.chunk(it, chunkSize, overlap) }
        return buildFromChunks(schema, variant, documents.size, chunks)
    }

    override fun buildFromChunks(schema: String, variant: String, documents: Int, chunks: List<DocumentChunk>): ChunkIndexReport {
        val safeSchema = requireSafeName(schema)
        val model = embeddingService.model
        createTable(safeSchema)

        val stored = storedHashes(safeSchema, variant, model)
        val changed = chunks.filter { stored[it.documentId to it.chunkIndex] != hash(it.tekst) }

        val start = System.nanoTime()
        val vectors = embeddingService.embed(changed.map { it.tekst })
        val embedSeconds = (System.nanoTime() - start) / NANOS_PER_SECOND

        store(safeSchema, variant, model, changed, vectors)
        deleteStale(safeSchema, variant, model, chunks)

        return ChunkIndexReport(
            documents = documents,
            splitDocuments = chunks.groupBy { it.documentId }.count { it.value.size > 1 },
            chunks = chunks.size,
            embedded = changed.size,
            embedSeconds = embedSeconds,
            storageBytes = storageBytes(safeSchema, variant, model),
        )
    }

    private fun createTable(schema: String) = database.withConnection { connection ->
        connection.createStatement().use { statement ->
            statement.execute("CREATE EXTENSION IF NOT EXISTS vector")
            statement.execute("CREATE SCHEMA IF NOT EXISTS $schema")
            // Net als bij document_embeddings zonder vaste lengte (het model bepaalt die: bge-m3 geeft 1024).
            statement.execute(
                """
                CREATE TABLE IF NOT EXISTS $schema.document_chunks (
                    variant      text    NOT NULL,
                    model        text    NOT NULL,
                    document_id  text    NOT NULL,
                    chunk_index  integer NOT NULL,
                    text         text    NOT NULL,
                    content_hash text    NOT NULL,
                    embedding    vector  NOT NULL,
                    PRIMARY KEY (variant, model, document_id, chunk_index)
                )
                """.trimIndent(),
            )
        }
    }

    private fun storedHashes(schema: String, variant: String, model: String): Map<Pair<String, Int>, String> =
        database.withConnection { connection ->
            connection.prepareStatement(
                "SELECT document_id, chunk_index, content_hash FROM $schema.document_chunks WHERE variant = ? AND model = ?",
            ).use { statement ->
                statement.setString(1, variant)
                statement.setString(2, model)
                statement.executeQuery().use { rows ->
                    buildMap { while (rows.next()) put(rows.getString(1) to rows.getInt(2), rows.getString(3)) }
                }
            }
        }

    private fun store(schema: String, variant: String, model: String, chunks: List<DocumentChunk>, vectors: List<FloatArray>) {
        if (chunks.isEmpty()) return
        database.withConnection { connection ->
            connection.prepareStatement(
                """
                INSERT INTO $schema.document_chunks (variant, model, document_id, chunk_index, text, content_hash, embedding)
                VALUES (?, ?, ?, ?, ?, ?, ?::vector)
                ON CONFLICT (variant, model, document_id, chunk_index)
                DO UPDATE SET text = EXCLUDED.text, content_hash = EXCLUDED.content_hash, embedding = EXCLUDED.embedding
                """.trimIndent(),
            ).use { insert ->
                chunks.forEachIndexed { index, chunk ->
                    insert.setString(1, variant)
                    insert.setString(2, model)
                    insert.setString(3, chunk.documentId)
                    insert.setInt(4, chunk.chunkIndex)
                    insert.setString(5, chunk.tekst)
                    insert.setString(6, hash(chunk.tekst))
                    insert.setString(7, toVectorLiteral(vectors[index]))
                    insert.addBatch()
                }
                insert.executeBatch()
            }
        }
    }

    // Fragmenten die niet meer bestaan (document weg, of minder fragmenten dan eerst) mogen niet blijven meedoen.
    private fun deleteStale(schema: String, variant: String, model: String, chunks: List<DocumentChunk>) {
        val current = chunks.map { "${it.documentId}#${it.chunkIndex}" }.toTypedArray()
        database.withConnection { connection ->
            connection.prepareStatement(
                "DELETE FROM $schema.document_chunks WHERE variant = ? AND model = ? AND NOT (document_id || '#' || chunk_index = ANY (?))",
            ).use { statement ->
                statement.setString(1, variant)
                statement.setString(2, model)
                statement.setArray(3, connection.createArrayOf("text", current))
                statement.executeUpdate()
            }
        }
    }

    private fun storageBytes(schema: String, variant: String, model: String): Long = database.withConnection { connection ->
        connection.prepareStatement(
            "SELECT coalesce(sum(pg_column_size(embedding) + pg_column_size(text)), 0) FROM $schema.document_chunks WHERE variant = ? AND model = ?",
        ).use { statement ->
            statement.setString(1, variant)
            statement.setString(2, model)
            statement.executeQuery().use { rows -> rows.next(); rows.getLong(1) }
        }
    }

    private fun hash(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}
