package nl.robbertvdzon.hkh.zoek.index.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.SearchIndexer

class PostgresSearchIndexer(private val database: Database) : SearchIndexer {

    override fun build(settings: SearchIndexSettings, documents: List<Document>) {
        val schema = requireSafeName(settings.schema)
        val config = requireSafeName(settings.textSearchConfig)

        database.withConnection { connection ->
            connection.autoCommit = false
            try {
                connection.createStatement().use { statement ->
                    statement.execute("CREATE EXTENSION IF NOT EXISTS pg_trgm")
                    statement.execute("CREATE SCHEMA IF NOT EXISTS $schema")
                    statement.execute("DROP TABLE IF EXISTS $schema.documents")
                    // search_vector wordt door PostgreSQL zelf bijgehouden uit search_text.
                    statement.execute(
                        """
                        CREATE TABLE $schema.documents (
                            id               text PRIMARY KEY,
                            title            text NOT NULL,
                            publication_date text NOT NULL,
                            original_text    text NOT NULL,
                            search_text      text NOT NULL,
                            search_vector    tsvector GENERATED ALWAYS AS (to_tsvector('$config'::regconfig, search_text)) STORED
                        )
                        """.trimIndent(),
                    )
                    statement.execute("CREATE INDEX documents_search_vector_idx ON $schema.documents USING GIN (search_vector)")
                    // Voor fuzzy zoeken met pg_trgm.
                    statement.execute("CREATE INDEX documents_search_text_trgm_idx ON $schema.documents USING GIN (search_text gin_trgm_ops)")
                }

                connection.prepareStatement(
                    "INSERT INTO $schema.documents (id, title, publication_date, original_text, search_text) VALUES (?, ?, ?, ?, ?)",
                ).use { insert ->
                    documents.forEach { document ->
                        insert.setString(1, document.id)
                        insert.setString(2, document.titel)
                        insert.setString(3, document.publicatiedatum)
                        insert.setString(4, document.tekst)
                        insert.setString(5, settings.normalizer.normalize(document.tekst))
                        insert.addBatch()
                    }
                    insert.executeBatch()
                }
                connection.commit()
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = true
            }
        }
    }
}
