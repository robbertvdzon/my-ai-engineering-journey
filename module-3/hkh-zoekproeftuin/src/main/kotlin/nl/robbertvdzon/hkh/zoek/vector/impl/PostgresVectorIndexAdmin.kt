package nl.robbertvdzon.hkh.zoek.vector.impl

import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import nl.robbertvdzon.hkh.zoek.vector.HnswSettings
import nl.robbertvdzon.hkh.zoek.vector.IndexBuildResult
import nl.robbertvdzon.hkh.zoek.vector.VectorIndexAdmin

// De kolom `embedding` heeft geen vaste lengte (type vector zonder dimensie), en HNSW heeft die wel nodig.
// Daarom een index op de uitdrukking embedding::vector(N): een zoekopdracht gebruikt hem alleen als hij dezelfde uitdrukking
// bevat (zie HnswVectorSearchEngine). De bestaande exacte zoekopdracht gebruikt hem dus nooit, ook niet per ongeluk.
class PostgresVectorIndexAdmin(private val database: Database) : VectorIndexAdmin {

    private fun indexName(schema: String) = "document_embeddings_hnsw_idx"

    override fun exists(schema: String): Boolean = database.withConnection { c ->
        c.prepareStatement("SELECT 1 FROM pg_indexes WHERE schemaname = ? AND indexname = ?").use {
            it.setString(1, requireSafeName(schema)); it.setString(2, indexName(schema))
            it.executeQuery().use { r -> r.next() }
        }
    }

    override fun build(schema: String, settings: HnswSettings): IndexBuildResult {
        drop(schema)
        val start = System.nanoTime()
        database.withConnection { c ->
            c.createStatement().use { s ->
                s.execute("SET maintenance_work_mem = '${settings.maintenanceWorkMem.filter { it.isLetterOrDigit() }}'")
                s.execute(
                    "CREATE INDEX ${indexName(schema)} ON ${requireSafeName(schema)}.document_embeddings " +
                        "USING hnsw ((embedding::vector(${settings.dimensions})) vector_cosine_ops) WITH (m = ${settings.m}, ef_construction = ${settings.efConstruction})",
                )
                s.execute("ANALYZE ${requireSafeName(schema)}.document_embeddings")
            }
        }
        return IndexBuildResult((System.nanoTime() - start) / 1_000_000, sizeBytes(schema))
    }

    override fun drop(schema: String) {
        database.withConnection { c -> c.createStatement().use { it.execute("DROP INDEX IF EXISTS ${requireSafeName(schema)}.${indexName(schema)}") } }
    }

    override fun sizeBytes(schema: String): Long = scalar("SELECT pg_relation_size('${requireSafeName(schema)}.${indexName(schema)}'::regclass)")

    override fun tableBytes(schema: String): Long = scalar("SELECT pg_table_size('${requireSafeName(schema)}.document_embeddings'::regclass)")

    private fun scalar(sql: String): Long = database.withConnection { c -> c.createStatement().use { s -> s.executeQuery(sql).use { it.next(); it.getLong(1) } } }
}
