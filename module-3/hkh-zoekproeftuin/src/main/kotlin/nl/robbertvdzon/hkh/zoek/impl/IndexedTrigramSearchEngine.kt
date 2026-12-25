package nl.robbertvdzon.hkh.zoek.impl

import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName

// Zelfde uitkomst als PostgresTrigramSearchEngine, maar zo geschreven dat PostgreSQL de GIN-trigramindex kan gebruiken.
// Het origineel zet `term <% search_text` in een CASE in de SELECT-lijst: dan telt PostgreSQL de gelijkenis voor élk document
// uit (een volledige scan). Hier staat `term <% search_text` als join-voorwaarde in een WHERE: dat operator kan de index gebruiken
// en zo blijven alleen documenten over die minstens één trigram delen. De score is nog steeds de som van word_similarity per term.
// De drempel (pg_trgm.word_similarity_threshold) werkt via dezelfde operator, dus de resultaten zijn gelijk.
class IndexedTrigramSearchEngine(
    private val database: Database,
    private val schema: String = "public",
    private val threshold: Double = 0.6,
    // De hybride zoekmachine gebruikt hooguit zoveel resultaten. Sorteren en afkappen gebeurt vóór het ophalen van de brontekst.
    private val limit: Int = 50,
    // Een term die in meer dan zoveel documenten voorkomt, wordt overgeslagen (null = niets overslaan): zo'n term onderscheidt niets,
    // de trigramindex helpt er niet bij (PostgreSQL scant dan terecht alles) en full-text search vindt hem al. Fuzzy is bedoeld voor
    // zeldzame namen met een afwijkende spelling. Het aantal documenten wordt via de full-text index geteld, afgekapt op deze grens.
    private val maxDocumentsPerTerm: Int? = null,
    override val name: String = "PostgreSQL pg_trgm (index)",
) : SearchEngine {

    override fun search(query: SearchQuery): List<SearchResult> {
        val allTerms = query.zoektermen.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (allTerms.isEmpty()) return emptyList()
        return database.withConnection { connection ->
            val terms = maxDocumentsPerTerm?.let { max -> allTerms.filter { selective(connection, it, max) } } ?: allTerms
            if (terms.isEmpty()) return@withConnection emptyList()
            connection.prepareStatement("SELECT set_config('pg_trgm.word_similarity_threshold', ?, false)").use { it.setString(1, threshold.toString()); it.execute() }
            connection.prepareStatement(sql(schema)).use { statement ->
                statement.setArray(1, connection.createArrayOf("text", terms.toTypedArray()))
                statement.setInt(2, limit)
                statement.executeQuery().use { readResults(it) }
            }
        }
    }

    private fun selective(connection: java.sql.Connection, term: String, max: Int): Boolean =
        connection.prepareStatement(
            "SELECT count(*) FROM (SELECT 1 FROM ${requireSafeName(schema)}.documents WHERE search_vector @@ plainto_tsquery('dutch', ?) LIMIT ?) c",
        ).use {
            it.setString(1, term); it.setInt(2, max + 1)
            it.executeQuery().use { rows -> rows.next(); rows.getInt(1) <= max }
        }

    // Dubbele termen in de oorspronkelijke zoekopdracht telden dubbel mee; hier niet. Dat verschilt alleen bij herhaalde termen.
    companion object {
        fun sql(schema: String, limit: String = "?") = """
            SELECT d.id, d.title, d.publication_date, d.original_text, m.score
            FROM (
                SELECT x.id, sum(x.s) AS score
                FROM unnest(?::text[]) AS t(term)
                CROSS JOIN LATERAL (
                    SELECT d.id, word_similarity(t.term, d.search_text) AS s
                    FROM ${requireSafeName(schema)}.documents d
                    WHERE t.term <% d.search_text
                ) x
                GROUP BY x.id
                ORDER BY score DESC, x.id
                LIMIT $limit
            ) m
            JOIN ${requireSafeName(schema)}.documents d ON d.id = m.id
            ORDER BY m.score DESC, d.id
        """.trimIndent()
    }
}
