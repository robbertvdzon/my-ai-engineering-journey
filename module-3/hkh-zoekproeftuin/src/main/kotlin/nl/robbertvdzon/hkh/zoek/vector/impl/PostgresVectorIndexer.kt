package nl.robbertvdzon.hkh.zoek.vector.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import nl.robbertvdzon.hkh.zoek.vector.VectorIndexReport
import nl.robbertvdzon.hkh.zoek.vector.VectorIndexer
import java.security.MessageDigest

private const val NANOS_PER_SECOND = 1_000_000_000.0

// Vectoren staan in een eigen tabel, los van schema.documents. Die tabel wordt bij elke herbouw van de
// zoekindex opnieuw gemaakt, de vectoren niet: een herbouw kost dus geen embedding-tijd.
// Per document en model één vector; zo staan vectoren van meerdere modellen naast elkaar.
class PostgresVectorIndexer(
    private val database: Database,
    private val embeddingService: EmbeddingService,
) : VectorIndexer {

    override fun build(schema: String, documents: List<Document>): VectorIndexReport {
        val safeSchema = requireSafeName(schema)
        val model = embeddingService.model
        createTable(safeSchema)

        val stored = storedHashes(safeSchema, model)
        val hashes = documents.associate { it.id to hash(it.tekst) }
        val changed = documents.filter { stored[it.id] != hashes.getValue(it.id) }

        val start = System.nanoTime()
        val vectors = embeddingService.embed(changed.map { it.tekst })
        val embedSeconds = (System.nanoTime() - start) / NANOS_PER_SECOND

        store(safeSchema, model, changed, vectors, hashes)
        deleteRemoved(safeSchema, model, documents.map { it.id })
        return VectorIndexReport(changed.size, documents.size - changed.size, embedSeconds)
    }

    private fun createTable(schema: String) = database.withConnection { connection ->
        connection.createStatement().use { statement ->
            statement.execute("CREATE EXTENSION IF NOT EXISTS vector")
            statement.execute("CREATE SCHEMA IF NOT EXISTS $schema")
            // Geen vaste lengte in de kolom: de lengte hangt van het model af (bge-m3: 1024).
            statement.execute(
                """
                CREATE TABLE IF NOT EXISTS $schema.document_embeddings (
                    document_id  text NOT NULL,
                    model        text NOT NULL,
                    content_hash text NOT NULL,
                    embedding    vector NOT NULL,
                    PRIMARY KEY (document_id, model)
                )
                """.trimIndent(),
            )
        }
    }

    private fun storedHashes(schema: String, model: String): Map<String, String> = database.withConnection { connection ->
        connection.prepareStatement("SELECT document_id, content_hash FROM $schema.document_embeddings WHERE model = ?").use { statement ->
            statement.setString(1, model)
            statement.executeQuery().use { rows ->
                buildMap { while (rows.next()) put(rows.getString(1), rows.getString(2)) }
            }
        }
    }

    private fun store(schema: String, model: String, documents: List<Document>, vectors: List<FloatArray>, hashes: Map<String, String>) {
        if (documents.isEmpty()) return
        database.withConnection { connection ->
            connection.prepareStatement(
                """
                INSERT INTO $schema.document_embeddings (document_id, model, content_hash, embedding)
                VALUES (?, ?, ?, ?::vector)
                ON CONFLICT (document_id, model) DO UPDATE SET content_hash = EXCLUDED.content_hash, embedding = EXCLUDED.embedding
                """.trimIndent(),
            ).use { insert ->
                documents.forEachIndexed { index, document ->
                    insert.setString(1, document.id)
                    insert.setString(2, model)
                    insert.setString(3, hashes.getValue(document.id))
                    insert.setString(4, toVectorLiteral(vectors[index]))
                    insert.addBatch()
                }
                insert.executeBatch()
            }
        }
    }

    // Vectoren van documenten die niet meer bestaan blijven anders ongemerkt in de zoekresultaten meedoen.
    private fun deleteRemoved(schema: String, model: String, currentIds: List<String>) = database.withConnection { connection ->
        connection.prepareStatement("DELETE FROM $schema.document_embeddings WHERE model = ? AND NOT (document_id = ANY (?))").use { statement ->
            statement.setString(1, model)
            statement.setArray(2, connection.createArrayOf("text", currentIds.toTypedArray()))
            statement.executeUpdate()
        }
    }

    private fun hash(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}

// pgvector leest een vector als tekst: [0.1,0.2,0.3]
internal fun toVectorLiteral(vector: FloatArray): String = vector.joinToString(",", "[", "]")
