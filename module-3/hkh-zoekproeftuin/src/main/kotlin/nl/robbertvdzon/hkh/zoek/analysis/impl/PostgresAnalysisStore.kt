package nl.robbertvdzon.hkh.zoek.analysis.impl

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisKey
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisOutcome
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisStore
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName

// Eén rij per (document, aanbieder, model, promptversie, aanpak). Het hele resultaat staat als JSON in `outcome`;
// de kolommen ernaast zijn er om te zoeken en te rapporteren.
class PostgresAnalysisStore(private val database: Database, schema: String) : AnalysisStore {
    private val schema = requireSafeName(schema)
    private val json = AnalysisJson()

    init {
        database.withConnection { connection ->
            connection.createStatement().use { statement ->
                statement.execute("CREATE SCHEMA IF NOT EXISTS $schema")
                statement.execute(
                    """
                    CREATE TABLE IF NOT EXISTS $schema.document_analyses (
                        document_id    text NOT NULL,
                        provider       text NOT NULL,
                        model          text NOT NULL,
                        prompt_version text NOT NULL,
                        mode           text NOT NULL,
                        content_hash   text NOT NULL,
                        outcome        jsonb NOT NULL,
                        duration_ms    double precision NOT NULL,
                        input_tokens   integer NOT NULL,
                        output_tokens  integer NOT NULL,
                        cost_usd       double precision,
                        created_at     timestamptz NOT NULL DEFAULT now(),
                        PRIMARY KEY (document_id, provider, model, prompt_version, mode)
                    )
                    """.trimIndent(),
                )
            }
        }
    }

    override fun find(key: AnalysisKey, contentHash: String): AnalysisOutcome? = database.withConnection { connection ->
        connection.prepareStatement(
            "SELECT outcome FROM $schema.document_analyses WHERE document_id = ? AND provider = ? AND model = ? AND prompt_version = ? AND mode = ? AND content_hash = ?",
        ).use { statement ->
            bindKey(statement, key)
            statement.setString(6, contentHash)
            statement.executeQuery().use { rows -> if (rows.next()) json.fromJson(rows.getString(1)) else null }
        }
    }

    override fun save(key: AnalysisKey, contentHash: String, outcome: AnalysisOutcome) {
        database.withConnection { connection ->
            connection.prepareStatement(
                """
                INSERT INTO $schema.document_analyses
                    (document_id, provider, model, prompt_version, mode, content_hash, outcome, duration_ms, input_tokens, output_tokens, cost_usd)
                VALUES (?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)
                ON CONFLICT (document_id, provider, model, prompt_version, mode) DO UPDATE SET
                    content_hash = EXCLUDED.content_hash, outcome = EXCLUDED.outcome, duration_ms = EXCLUDED.duration_ms,
                    input_tokens = EXCLUDED.input_tokens, output_tokens = EXCLUDED.output_tokens, cost_usd = EXCLUDED.cost_usd, created_at = now()
                """.trimIndent(),
            ).use { statement ->
                bindKey(statement, key)
                statement.setString(6, contentHash)
                statement.setString(7, json.toJson(outcome.copy(reused = false)))
                statement.setDouble(8, outcome.usage.durationMs)
                statement.setInt(9, outcome.usage.inputTokens)
                statement.setInt(10, outcome.usage.outputTokens)
                if (outcome.usage.costUsd == null) statement.setNull(11, java.sql.Types.DOUBLE) else statement.setDouble(11, outcome.usage.costUsd)
                statement.executeUpdate()
            }
        }
    }

    override fun loadAll(provider: String, model: String, promptVersion: String, mode: AnalysisMode): Map<String, AnalysisOutcome> =
        database.withConnection { connection ->
            connection.prepareStatement(
                "SELECT document_id, outcome FROM $schema.document_analyses WHERE provider = ? AND model = ? AND prompt_version = ? AND mode = ?",
            ).use { statement ->
                statement.setString(1, provider)
                statement.setString(2, model)
                statement.setString(3, promptVersion)
                statement.setString(4, mode.name)
                statement.executeQuery().use { rows ->
                    buildMap { while (rows.next()) put(rows.getString(1), json.fromJson(rows.getString(2))) }
                }
            }
        }

    private fun bindKey(statement: java.sql.PreparedStatement, key: AnalysisKey) {
        statement.setString(1, key.documentId)
        statement.setString(2, key.provider)
        statement.setString(3, key.model)
        statement.setString(4, key.promptVersion)
        statement.setString(5, key.mode.name)
    }
}
