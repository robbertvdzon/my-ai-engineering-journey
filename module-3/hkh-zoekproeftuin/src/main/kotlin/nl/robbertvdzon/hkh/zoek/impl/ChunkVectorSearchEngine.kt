package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.MeasuredSearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import nl.robbertvdzon.hkh.zoek.vector.impl.toVectorLiteral

private const val NANOS_PER_MS = 1_000_000.0

// Vectorzoeken op fragmenten: de vraag wordt vergeleken met alle fragmenten van één variant (exact, cosinus).
// Per document telt het beste fragment: dat bepaalt de score en staat als `fragment` in het resultaat.
// Zo vullen meerdere fragmenten van één artikel de lijst niet op, en meet de benchmark documenten.
class ChunkVectorSearchEngine(
    private val database: Database,
    private val embeddingService: EmbeddingService,
    private val variant: String,
    override val name: String,
    private val schema: String = "public",
    private val limit: Int = 10,
) : MeasuredSearchEngine {

    override var lastStepTimingsMs: Map<String, Double> = emptyMap()
        private set

    override fun search(query: SearchQuery): List<SearchResult> {
        val embedStart = System.nanoTime()
        val vector = embeddingService.embed(query.vraag)
        val embedMs = (System.nanoTime() - embedStart) / NANOS_PER_MS

        val safeSchema = requireSafeName(schema)
        // De vraagvector één keer inlezen (zie VectorSearchEngine). DISTINCT ON houdt per document het dichtstbijzijnde fragment over.
        val sql = """
            WITH q AS (SELECT ?::vector AS vector),
            best AS (
                SELECT DISTINCT ON (c.document_id) c.document_id, c.text AS fragment, c.embedding <=> q.vector AS distance
                FROM q, $safeSchema.document_chunks c
                WHERE c.variant = ? AND c.model = ?
                ORDER BY c.document_id, c.embedding <=> q.vector
            )
            SELECT d.id, d.title, d.publication_date, d.original_text, 1 - best.distance AS score, best.fragment
            FROM best JOIN $safeSchema.documents d ON d.id = best.document_id
            ORDER BY best.distance, d.id
            LIMIT ?
        """.trimIndent()

        val searchStart = System.nanoTime()
        val results = database.withConnection { connection ->
            connection.prepareStatement(sql).use { statement ->
                statement.setString(1, toVectorLiteral(vector))
                statement.setString(2, variant)
                statement.setString(3, embeddingService.model)
                statement.setInt(4, limit)
                statement.executeQuery().use { rows ->
                    buildList {
                        while (rows.next()) {
                            val document = Document(rows.getString("id"), rows.getString("title"), rows.getString("publication_date"), rows.getString("original_text"))
                            add(SearchResult(document, rows.getDouble("score"), rows.getString("fragment")))
                        }
                    }
                }
            }
        }
        val searchMs = (System.nanoTime() - searchStart) / NANOS_PER_MS

        lastStepTimingsMs = linkedMapOf("Vraag omzetten naar vector" to embedMs, "Zoeken in PostgreSQL" to searchMs)
        return results
    }
}
