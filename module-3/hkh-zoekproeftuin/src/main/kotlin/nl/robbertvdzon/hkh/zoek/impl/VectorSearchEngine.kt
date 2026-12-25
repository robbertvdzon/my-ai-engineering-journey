package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.MeasuredSearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import nl.robbertvdzon.hkh.zoek.vector.impl.toVectorLiteral

private const val NANOS_PER_MS = 1_000_000.0

// Vectorzoeken: de vraag wordt een vector, daarna komen de documenten met de dichtstbijzijnde vector bovenaan.
// Dit is exact zoeken: elke vector wordt vergeleken (geen HNSW of IVFFlat). Bij 700 documenten is dat snel genoeg
// en er gaat niets verloren aan benadering.
// Er is geen ondergrens voor de gelijkenis: de beste `limit` documenten komen altijd terug, ook als ze er niet op lijken.
// De zoektermen worden niet gebruikt; vectorzoeken zoekt op betekenis van de hele vraag.
class VectorSearchEngine(
    private val database: Database,
    private val embeddingService: EmbeddingService,
    private val schema: String = "public",
    private val limit: Int = 10,
    override val name: String = "pgvector (${embeddingService.model})",
) : MeasuredSearchEngine {

    override var lastStepTimingsMs: Map<String, Double> = emptyMap()
        private set

    override fun search(query: SearchQuery): List<SearchResult> {
        val embedStart = System.nanoTime()
        val vector = embeddingService.embed(query.vraag)
        val embedMs = (System.nanoTime() - embedStart) / NANOS_PER_MS

        val searchStart = System.nanoTime()
        val results = searchVector(vector)
        val searchMs = (System.nanoTime() - searchStart) / NANOS_PER_MS

        lastStepTimingsMs = linkedMapOf("Vraag omzetten naar vector" to embedMs, "Zoeken in PostgreSQL" to searchMs)
        return results
    }

    // Zoeken met een vector die al berekend is (voor de vergelijking met HNSW en voor de cache).
    fun searchVector(vector: FloatArray): List<SearchResult> {
        // <=> is cosinusafstand: 0 = zelfde richting, 2 = tegengesteld. De score is 1 - afstand: hoger = dichterbij.
        // De vraagvector wordt in een subquery één keer uit de tekst gelezen. Zonder dat doet PostgreSQL het per document
        // opnieuw (1024 getallen inlezen, 700 keer), en dat kostte ruim 100 ms in plaats van een paar.
        val sql = """
            SELECT d.id, d.title, d.publication_date, d.original_text, 1 - (e.embedding <=> q.vector) AS score
            FROM (SELECT ?::vector AS vector) q,
                 ${requireSafeName(schema)}.document_embeddings e
            JOIN ${requireSafeName(schema)}.documents d ON d.id = e.document_id
            WHERE e.model = ?
            ORDER BY e.embedding <=> q.vector, d.id
            LIMIT ?
        """.trimIndent()
        val literal = toVectorLiteral(vector)
        return database.withConnection { connection ->
            connection.prepareStatement(sql).use { statement ->
                statement.setString(1, literal)
                statement.setString(2, embeddingService.model)
                statement.setInt(3, limit)
                statement.executeQuery().use { rows -> readResults(rows) }
            }
        }
    }
}
