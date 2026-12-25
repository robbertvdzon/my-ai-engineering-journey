package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.graph.GraphContent
import nl.robbertvdzon.hkh.zoek.graph.GraphStore
import nl.robbertvdzon.hkh.zoek.graph.Ontology
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import java.sql.Connection
import java.sql.Types

// De graph in PostgreSQL, in tabellen met de namen uit de opdracht. De bronverwijzingen (document_id) zijn tekst:
// de documenten zelf staan in het zoekschema (proef.documents), niet in de graph.
class PostgresGraphStore(private val database: Database, schema: String, private val normalizer: NameNormalizer) : GraphStore {
    private val schema = requireSafeName(schema)

    override fun replace(ontology: Ontology, content: GraphContent) {
        database.withConnection { connection ->
            connection.autoCommit = false
            try {
                createTables(connection)
                insertOntology(connection, ontology)
                insertContent(connection, content)
                connection.commit()
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = true
            }
        }
    }

    private fun createTables(connection: Connection) = connection.createStatement().use { s ->
        s.execute("CREATE EXTENSION IF NOT EXISTS pg_trgm")
        s.execute("DROP SCHEMA IF EXISTS $schema CASCADE")
        s.execute("CREATE SCHEMA $schema")
        s.execute("CREATE TABLE $schema.entity_types (id text PRIMARY KEY, parent_id text, description text NOT NULL)")
        s.execute(
            """
            CREATE TABLE $schema.relation_types (
                id text PRIMARY KEY, parent_id text, description text NOT NULL, object_kind text NOT NULL,
                domain_type text, range_type text, functional boolean NOT NULL, stateful boolean NOT NULL,
                confirming boolean NOT NULL, traversable boolean NOT NULL
            )
            """.trimIndent(),
        )
        s.execute(
            """
            CREATE TABLE $schema.entities (
                id text PRIMARY KEY, type_id text NOT NULL REFERENCES $schema.entity_types(id), name text NOT NULL,
                review_status text NOT NULL, document_count integer NOT NULL, note text, name_key text NOT NULL
            )
            """.trimIndent(),
        )
        s.execute("CREATE INDEX entities_name_trgm ON $schema.entities USING gin (name_key gin_trgm_ops)")
        s.execute("CREATE INDEX entities_type ON $schema.entities (type_id)")
        s.execute(
            """
            CREATE TABLE $schema.entity_aliases (
                entity_id text NOT NULL REFERENCES $schema.entities(id), alias text NOT NULL, document_id text, method text NOT NULL, alias_key text NOT NULL
            )
            """.trimIndent(),
        )
        s.execute("CREATE INDEX aliases_trgm ON $schema.entity_aliases USING gin (alias_key gin_trgm_ops)")
        s.execute("CREATE INDEX aliases_entity ON $schema.entity_aliases (entity_id)")
        s.execute(
            """
            CREATE TABLE $schema.relations (
                id text PRIMARY KEY, subject_id text NOT NULL REFERENCES $schema.entities(id),
                relation_type_id text NOT NULL REFERENCES $schema.relation_types(id),
                object_entity_id text REFERENCES $schema.entities(id), object_value text, relation_text text NOT NULL,
                year integer, valid_from integer, valid_until integer, certainty text NOT NULL, evidence_count integer NOT NULL,
                CHECK ((object_entity_id IS NULL) <> (object_value IS NULL))
            )
            """.trimIndent(),
        )
        s.execute("CREATE INDEX relations_subject ON $schema.relations (subject_id)")
        s.execute("CREATE INDEX relations_object ON $schema.relations (object_entity_id)")
        s.execute("CREATE INDEX relations_type ON $schema.relations (relation_type_id)")
        s.execute(
            """
            CREATE TABLE $schema.relation_evidence (
                id text PRIMARY KEY, relation_id text NOT NULL REFERENCES $schema.relations(id), document_id text NOT NULL,
                evidence text NOT NULL, certainty text NOT NULL, year integer
            )
            """.trimIndent(),
        )
        s.execute("CREATE INDEX evidence_relation ON $schema.relation_evidence (relation_id)")
        s.execute("CREATE INDEX evidence_document ON $schema.relation_evidence (document_id)")
        s.execute(
            """
            CREATE TABLE $schema.entity_mentions (
                id text PRIMARY KEY, document_id text NOT NULL, role text NOT NULL, raw_name text NOT NULL,
                entity_id text NOT NULL REFERENCES $schema.entities(id), resolution text NOT NULL
            )
            """.trimIndent(),
        )
        s.execute("CREATE INDEX mentions_entity ON $schema.entity_mentions (entity_id)")
        s.execute("CREATE INDEX mentions_document ON $schema.entity_mentions (document_id)")
        s.execute(
            """
            CREATE TABLE $schema.entity_candidate_links (
                entity_a text NOT NULL REFERENCES $schema.entities(id), entity_b text NOT NULL REFERENCES $schema.entities(id),
                score double precision NOT NULL, method text NOT NULL, reason text NOT NULL, status text NOT NULL,
                PRIMARY KEY (entity_a, entity_b, method)
            )
            """.trimIndent(),
        )
    }

    private fun insertOntology(connection: Connection, ontology: Ontology) {
        // Ouders eerst is niet nodig: er is geen verwijzing van een type naar zijn ouder in de database.
        connection.prepareStatement("INSERT INTO $schema.entity_types VALUES (?, ?, ?)").use { st ->
            ontology.entityTypes.values.forEach { st.setString(1, it.id); st.setString(2, it.parentId); st.setString(3, it.description); st.addBatch() }
            st.executeBatch()
        }
        connection.prepareStatement("INSERT INTO $schema.relation_types VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)").use { st ->
            ontology.relationTypes.values.forEach {
                st.setString(1, it.id); st.setString(2, it.parentId); st.setString(3, it.description); st.setString(4, it.objectKind.name)
                st.setString(5, it.domainType); st.setString(6, it.rangeType); st.setBoolean(7, it.functional); st.setBoolean(8, it.stateful)
                st.setBoolean(9, it.confirming); st.setBoolean(10, it.traversable); st.addBatch()
            }
            st.executeBatch()
        }
    }

    private fun insertContent(connection: Connection, content: GraphContent) {
        connection.prepareStatement("INSERT INTO $schema.entities VALUES (?, ?, ?, ?, ?, ?, ?)").use { st ->
            content.entities.forEach {
                st.setString(1, it.id); st.setString(2, it.typeId); st.setString(3, it.name); st.setString(4, it.reviewStatus.name)
                st.setInt(5, it.documentCount); st.setString(6, it.note); st.setString(7, normalizer.key(it.name)); st.addBatch()
            }
            st.executeBatch()
        }
        connection.prepareStatement("INSERT INTO $schema.entity_aliases VALUES (?, ?, ?, ?, ?)").use { st ->
            content.aliases.forEach { st.setString(1, it.entityId); st.setString(2, it.alias); st.setString(3, it.documentId); st.setString(4, it.method); st.setString(5, normalizer.key(it.alias)); st.addBatch() }
            st.executeBatch()
        }
        connection.prepareStatement("INSERT INTO $schema.relations VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)").use { st ->
            content.relations.forEach {
                st.setString(1, it.id); st.setString(2, it.subjectId); st.setString(3, it.typeId); st.setString(4, it.objectEntityId)
                st.setString(5, it.objectValue); st.setString(6, it.relationText)
                setInt(st, 7, it.year); setInt(st, 8, it.validFrom); setInt(st, 9, it.validUntil)
                st.setString(10, it.certainty); st.setInt(11, it.evidenceCount); st.addBatch()
            }
            st.executeBatch()
        }
        connection.prepareStatement("INSERT INTO $schema.relation_evidence VALUES (?, ?, ?, ?, ?, ?)").use { st ->
            content.evidence.forEach {
                st.setString(1, it.id); st.setString(2, it.relationId); st.setString(3, it.documentId); st.setString(4, it.evidence)
                st.setString(5, it.certainty); setInt(st, 6, it.year); st.addBatch()
            }
            st.executeBatch()
        }
        connection.prepareStatement("INSERT INTO $schema.entity_mentions VALUES (?, ?, ?, ?, ?, ?)").use { st ->
            content.mentions.forEach {
                st.setString(1, it.id); st.setString(2, it.documentId); st.setString(3, it.role.name); st.setString(4, it.rawName)
                st.setString(5, it.entityId); st.setString(6, it.resolution.name); st.addBatch()
            }
            st.executeBatch()
        }
        connection.prepareStatement("INSERT INTO $schema.entity_candidate_links VALUES (?, ?, ?, ?, ?, ?)").use { st ->
            content.candidateLinks.forEach {
                st.setString(1, it.entityAId); st.setString(2, it.entityBId); st.setDouble(3, it.score); st.setString(4, it.method)
                st.setString(5, it.reason); st.setString(6, it.status.name); st.addBatch()
            }
            st.executeBatch()
        }
    }

    private fun setInt(st: java.sql.PreparedStatement, index: Int, value: Int?) {
        if (value == null) st.setNull(index, Types.INTEGER) else st.setInt(index, value)
    }

    override fun addFuzzyCandidates(threshold: Double, typeIds: Set<String>): Int = database.withConnection { connection ->
        // Gelijkende namen van hetzelfde type. Twee entiteiten in dezelfde bron zijn bewust verschillend gehouden en vallen af,
        // evenals gelijke namen (die zijn al op naam beoordeeld) en paren waarover al een beslissing is vastgelegd.
        val inserted = connection.prepareStatement(
            """
            INSERT INTO $schema.entity_candidate_links (entity_a, entity_b, score, method, reason, status)
            SELECT a.id, b.id, similarity(a.name_key, b.name_key), 'fuzzy naam', 'gelijkende schrijfwijze', 'OPEN'
            FROM $schema.entities a
            JOIN $schema.entities b ON a.id < b.id AND a.type_id = b.type_id AND a.name_key % b.name_key
            WHERE a.type_id = ANY(?) AND a.name_key <> b.name_key AND a.name_key !~ '[0-9]' AND b.name_key !~ '[0-9]'
              AND similarity(a.name_key, b.name_key) >= ?
              AND NOT EXISTS (
                  SELECT 1 FROM $schema.entity_mentions ma JOIN $schema.entity_mentions mb ON ma.document_id = mb.document_id
                  WHERE ma.entity_id = a.id AND mb.entity_id = b.id)
              AND NOT EXISTS (
                  SELECT 1 FROM $schema.entity_candidate_links c WHERE c.entity_a = a.id AND c.entity_b = b.id)
            """.trimIndent(),
        ).use { st -> st.setArray(1, connection.createArrayOf("text", typeIds.toTypedArray())); st.setDouble(2, threshold); st.executeUpdate() }
        connection.createStatement().use { s ->
            s.execute(
                """
                UPDATE $schema.entities SET review_status = 'NEEDS_REVIEW' WHERE id IN (
                    SELECT entity_a FROM $schema.entity_candidate_links WHERE status = 'OPEN'
                    UNION SELECT entity_b FROM $schema.entity_candidate_links WHERE status = 'OPEN')
                """.trimIndent(),
            )
            s.execute(
                """
                UPDATE $schema.entity_mentions SET resolution = 'NEEDS_REVIEW'
                WHERE resolution IN ('NEW', 'SAME_DOCUMENT') AND entity_id IN (SELECT id FROM $schema.entities WHERE review_status = 'NEEDS_REVIEW')
                """.trimIndent(),
            )
        }
        inserted
    }
}
