package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import java.sql.ResultSet

// PostgreSQL Full-Text Search: minstens één zoekterm moet overeenkomen (OR), gerangschikt met ts_rank_cd.
class PostgresSearchEngine(
    private val database: Database,
    private val schema: String = "public",
    private val textSearchConfig: String = "dutch",
    override val name: String = "PostgreSQL Full-Text Search",
) : SearchEngine {

    override fun search(query: SearchQuery): List<SearchResult> {
        val terms = query.zoektermen.map { it.trim() }.filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()

        // Elke term wordt een eigen tsquery (de woorden binnen één term horen bij elkaar); de termen worden met OR ('||') verbonden.
        val config = requireSafeName(textSearchConfig)
        val tsQuery = terms.joinToString(" || ") { "plainto_tsquery('$config'::regconfig, ?)" }
        val sql = """
            SELECT d.id, d.title, d.publication_date, d.original_text, ts_rank_cd(d.search_vector, q.query) AS score
            FROM ${requireSafeName(schema)}.documents d, (SELECT $tsQuery AS query) q
            WHERE d.search_vector @@ q.query
            ORDER BY score DESC, d.id
        """.trimIndent()

        return database.withConnection { connection ->
            connection.prepareStatement(sql).use { statement ->
                terms.forEachIndexed { index, term -> statement.setString(index + 1, term) }
                statement.executeQuery().use { rows -> readResults(rows) }
            }
        }
    }
}

internal fun readResults(rows: ResultSet): List<SearchResult> {
    val results = mutableListOf<SearchResult>()
    while (rows.next()) {
        val document = Document(
            id = rows.getString("id"),
            titel = rows.getString("title"),
            publicatiedatum = rows.getString("publication_date"),
            tekst = rows.getString("original_text"),
        )
        results += SearchResult(document, rows.getDouble("score"))
    }
    return results
}
