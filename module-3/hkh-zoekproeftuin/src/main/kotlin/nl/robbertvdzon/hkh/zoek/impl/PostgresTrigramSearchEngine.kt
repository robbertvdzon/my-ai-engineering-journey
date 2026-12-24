package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName

// Fuzzy zoeken met pg_trgm: een term telt mee als hij genoeg lijkt op een deel van de zoektekst.
// De score is de som van de gelijkenis van alle termen die meetellen.
class PostgresTrigramSearchEngine(
    private val database: Database,
    private val schema: String = "public",
    private val threshold: Double = 0.6, // de standaardwaarde van PostgreSQL
    override val name: String = "PostgreSQL pg_trgm",
) : SearchEngine {

    override fun search(query: SearchQuery): List<SearchResult> {
        val terms = query.zoektermen.map { it.trim() }.filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()

        val score = terms.joinToString(" + ") { "CASE WHEN ? <% d.search_text THEN word_similarity(?, d.search_text) ELSE 0 END" }
        val sql = """
            SELECT id, title, publication_date, original_text, score FROM (
                SELECT d.id, d.title, d.publication_date, d.original_text, ($score) AS score
                FROM ${requireSafeName(schema)}.documents d
            ) scored
            WHERE score > 0
            ORDER BY score DESC, id
        """.trimIndent()

        return database.withConnection { connection ->
            // De drempel geldt voor deze verbinding; elke zoekactie zet hem opnieuw.
            connection.prepareStatement("SELECT set_config('pg_trgm.word_similarity_threshold', ?, false)").use {
                it.setString(1, threshold.toString())
                it.execute()
            }
            connection.prepareStatement(sql).use { statement ->
                terms.forEachIndexed { index, term ->
                    statement.setString(2 * index + 1, term)
                    statement.setString(2 * index + 2, term)
                }
                statement.executeQuery().use { rows -> readResults(rows) }
            }
        }
    }
}
