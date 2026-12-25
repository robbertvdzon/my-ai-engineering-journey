package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.MeasuredSearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import nl.robbertvdzon.hkh.zoek.vector.impl.toVectorLiteral

private const val NANOS_PER_MS = 1_000_000.0

// Vectorzoeken via de HNSW-index: benaderend, dus een document kan gemist worden, maar veel sneller dan elke vector vergelijken.
// ef_search is het aantal kandidaten dat HNSW bekijkt; het moet minstens `limit` zijn, anders geeft de index minder terug.
// De index staat op embedding::vector(N), en de query gebruikt dezelfde uitdrukking, anders kiest PostgreSQL de index niet.
class HnswVectorSearchEngine(
    private val database: Database,
    private val embeddingService: EmbeddingService,
    private val dimensions: Int,
    private val efSearch: Int,
    private val schema: String = "public",
    private val limit: Int = 10,
    override val name: String = "HNSW (ef_search=$efSearch)",
) : MeasuredSearchEngine {

    @Volatile
    override var lastStepTimingsMs: Map<String, Double> = emptyMap()
        private set

    override fun search(query: SearchQuery): List<SearchResult> {
        val embedStart = System.nanoTime()
        val vector = embeddingService.embed(query.vraag)
        val embedMs = (System.nanoTime() - embedStart) / NANOS_PER_MS
        val start = System.nanoTime()
        val results = searchVector(vector)
        lastStepTimingsMs = linkedMapOf("Vraag omzetten naar vector" to embedMs, "Zoeken in PostgreSQL" to (System.nanoTime() - start) / NANOS_PER_MS)
        return results
    }

    // Los beschikbaar zodat de HNSW-meting dezelfde vraagvectoren aan exact en HNSW kan geven.
    fun searchVector(vector: FloatArray): List<SearchResult> {
        val sql = """
            SELECT d.id, d.title, d.publication_date, d.original_text, 1 - (e.embedding::vector($dimensions) <=> q.vector) AS score
            FROM (SELECT ?::vector($dimensions) AS vector) q,
                 ${requireSafeName(schema)}.document_embeddings e
            JOIN ${requireSafeName(schema)}.documents d ON d.id = e.document_id
            WHERE e.model = ?
            ORDER BY e.embedding::vector($dimensions) <=> q.vector
            LIMIT ?
        """.trimIndent()
        return database.withConnection { connection ->
            connection.createStatement().use { it.execute("SET hnsw.ef_search = $efSearch") }
            // Geen iteratieve scan: alle vectoren hebben hetzelfde model, dus het filter laat niets weg en ef_search blijft de enige knop.
            connection.createStatement().use { it.execute("SET hnsw.iterative_scan = off") }
            connection.prepareStatement(sql).use { statement ->
                statement.setString(1, toVectorLiteral(vector))
                statement.setString(2, embeddingService.model)
                statement.setInt(3, limit)
                statement.executeQuery().use { readResults(it) }
            }
        }
    }
}
