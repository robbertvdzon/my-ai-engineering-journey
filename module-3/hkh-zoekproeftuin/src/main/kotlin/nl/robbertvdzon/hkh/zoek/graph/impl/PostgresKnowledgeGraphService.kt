package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.graph.CandidateLink
import nl.robbertvdzon.hkh.zoek.graph.CandidateStatus
import nl.robbertvdzon.hkh.zoek.graph.Claim
import nl.robbertvdzon.hkh.zoek.graph.Connection
import nl.robbertvdzon.hkh.zoek.graph.Contradiction
import nl.robbertvdzon.hkh.zoek.graph.Entity
import nl.robbertvdzon.hkh.zoek.graph.EntityAlias
import nl.robbertvdzon.hkh.zoek.graph.EntityMatch
import nl.robbertvdzon.hkh.zoek.graph.Evidence
import nl.robbertvdzon.hkh.zoek.graph.KnowledgeGraphService
import nl.robbertvdzon.hkh.zoek.graph.Relation
import nl.robbertvdzon.hkh.zoek.graph.ReviewStatus
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName
import java.sql.ResultSet

// De vragen aan de graph als SQL op de tabellen van PostgresGraphStore. Volgen over meerdere relaties gebeurt laag voor laag
// (één query per afstand, met `= ANY(?)`), zodat knooppunten met erg veel relaties niet worden uitgebreid.
class PostgresKnowledgeGraphService(
    private val database: Database,
    schema: String,
    private val normalizer: NameNormalizer,
    private val hubMaximum: Int,
) : KnowledgeGraphService {
    private val schema = requireSafeName(schema)

    private val entityColumns = "e.id, e.type_id, e.name, e.review_status, e.document_count, e.note"

    private fun entity(rows: ResultSet) = Entity(
        rows.getString("id"), rows.getString("type_id"), rows.getString("name"),
        ReviewStatus.valueOf(rows.getString("review_status")), rows.getInt("document_count"), rows.getString("note"),
    )

    override fun findEntities(name: String, minimumScore: Double): List<Entity> = findEntityMatches(name, minimumScore).map { it.entity }

    override fun findEntityMatches(name: String, minimumScore: Double): List<EntityMatch> {
        val key = normalizer.key(normalizer.clean(name).display)
        if (key.isEmpty()) return emptyList()
        val score = "CASE WHEN %1\$s = ? THEN 1.0 WHEN ? = ANY(string_to_array(%1\$s, ' ')) THEN 0.9 ELSE similarity(%1\$s, ?) END"
        val sql = """
            SELECT $entityColumns, best.score, best.matched FROM (
                SELECT entity_id, max(score) AS score, (array_agg(matched ORDER BY score DESC))[1] AS matched FROM (
                    SELECT id AS entity_id, name AS matched, ${score.format("name_key")} AS score FROM $schema.entities
                    WHERE name_key % ? OR ? = ANY(string_to_array(name_key, ' '))
                    UNION ALL
                    SELECT entity_id, alias AS matched, ${score.format("alias_key")} AS score FROM $schema.entity_aliases
                    WHERE alias_key % ? OR ? = ANY(string_to_array(alias_key, ' '))
                ) x WHERE score >= ? GROUP BY entity_id
            ) best JOIN $schema.entities e ON e.id = best.entity_id
            ORDER BY best.score DESC, e.document_count DESC, e.name LIMIT 25
        """.trimIndent()
        return database.withConnection { connection ->
            connection.prepareStatement(sql).use { st ->
                var i = 1
                repeat(3) { st.setString(i++, key) }
                repeat(2) { st.setString(i++, key) }
                repeat(3) { st.setString(i++, key) }
                repeat(2) { st.setString(i++, key) }
                st.setDouble(i, minimumScore)
                st.executeQuery().use { rows ->
                    buildList { while (rows.next()) add(EntityMatch(entity(rows), rows.getDouble("score"), rows.getString("matched"))) }
                }
            }
        }
    }

    override fun getEntity(entityId: String): Entity? = database.withConnection { connection ->
        connection.prepareStatement("SELECT $entityColumns FROM $schema.entities e WHERE e.id = ?").use { st ->
            st.setString(1, entityId)
            st.executeQuery().use { rows -> if (rows.next()) entity(rows) else null }
        }
    }

    override fun findAliases(entityId: String): List<EntityAlias> = database.withConnection { connection ->
        connection.prepareStatement("SELECT alias, document_id, method FROM $schema.entity_aliases WHERE entity_id = ? ORDER BY alias").use { st ->
            st.setString(1, entityId)
            st.executeQuery().use { rows -> buildList { while (rows.next()) add(EntityAlias(entityId, rows.getString(1), rows.getString(2), rows.getString(3))) } }
        }
    }

    private fun relation(rows: ResultSet) = Relation(
        rows.getString("id"), rows.getString("subject_id"), rows.getString("relation_type_id"), rows.getString("object_entity_id"),
        rows.getString("object_value"), rows.getString("relation_text"), rows.getObject("year") as Int?, rows.getObject("valid_from") as Int?,
        rows.getObject("valid_until") as Int?, rows.getString("certainty"), rows.getInt("evidence_count"),
    )

    override fun findRelations(entityId: String): List<Relation> = database.withConnection { connection ->
        connection.prepareStatement("SELECT * FROM $schema.relations WHERE subject_id = ? OR object_entity_id = ? ORDER BY id").use { st ->
            st.setString(1, entityId); st.setString(2, entityId)
            st.executeQuery().use { rows -> buildList { while (rows.next()) add(relation(rows)) } }
        }
    }

    override fun findEvidence(relationId: String): List<Evidence> = database.withConnection { connection ->
        connection.prepareStatement("SELECT * FROM $schema.relation_evidence WHERE relation_id = ? ORDER BY id").use { st ->
            st.setString(1, relationId)
            st.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) add(Evidence(rows.getString("id"), relationId, rows.getString("document_id"), rows.getString("evidence"), rows.getString("certainty"), rows.getObject("year") as Int?))
                }
            }
        }
    }

    // ---- volgen ----

    private data class Step(val relationId: String, val subjectId: String, val objectId: String)

    private fun steps(frontier: Collection<String>): List<Step> = database.withConnection { connection ->
        connection.prepareStatement(
            """
            SELECT r.id, r.subject_id, r.object_entity_id FROM $schema.relations r
            JOIN $schema.relation_types t ON t.id = r.relation_type_id
            WHERE t.traversable AND r.object_entity_id IS NOT NULL AND (r.subject_id = ANY(?) OR r.object_entity_id = ANY(?))
            """.trimIndent(),
        ).use { st ->
            val array = connection.createArrayOf("text", frontier.toTypedArray())
            st.setArray(1, array); st.setArray(2, array)
            st.executeQuery().use { rows -> buildList { while (rows.next()) add(Step(rows.getString(1), rows.getString(2), rows.getString(3))) } }
        }
    }

    private fun degrees(entityIds: Collection<String>): Map<String, Int> = if (entityIds.isEmpty()) emptyMap() else database.withConnection { connection ->
        connection.prepareStatement(
            """
            SELECT id, count(*) FROM (
                SELECT r.subject_id AS id FROM $schema.relations r JOIN $schema.relation_types t ON t.id = r.relation_type_id WHERE t.traversable AND r.object_entity_id IS NOT NULL
                UNION ALL
                SELECT r.object_entity_id FROM $schema.relations r JOIN $schema.relation_types t ON t.id = r.relation_type_id WHERE t.traversable AND r.object_entity_id IS NOT NULL
            ) x WHERE id = ANY(?) GROUP BY id
            """.trimIndent(),
        ).use { st ->
            st.setArray(1, connection.createArrayOf("text", entityIds.toTypedArray()))
            st.executeQuery().use { rows -> buildMap { while (rows.next()) put(rows.getString(1), rows.getInt(2)) } }
        }
    }

    // Breedte-eerst vanaf de start. Een knooppunt met meer relaties dan het hubmaximum telt mee als verbonden, maar wordt niet uitgebreid.
    private fun walk(startId: String, depth: Int, targetId: String? = null): Pair<Map<String, Int>, Map<String, Step>> {
        val distance = mutableMapOf(startId to 0)
        val via = mutableMapOf<String, Step>()
        var frontier = listOf(startId)
        for (level in 1..depth) {
            if (frontier.isEmpty()) break
            val found = mutableSetOf<String>()
            steps(frontier).forEach { step ->
                val other = if (step.subjectId in frontier) step.objectId else step.subjectId
                if (other !in distance) { distance[other] = level; via[other] = step; found += other }
            }
            if (targetId != null && targetId in found) break
            val degree = degrees(found)
            frontier = found.filter { (degree[it] ?: 0) <= hubMaximum }
        }
        return distance to via
    }

    override fun findConnections(entityId: String, depth: Int): List<Connection> {
        val (distance, _) = walk(entityId, depth)
        val ids = distance.keys - entityId
        if (ids.isEmpty()) return emptyList()
        val entities = entitiesById(ids)
        return ids.mapNotNull { id -> entities[id]?.let { Connection(it, distance.getValue(id)) } }.sortedWith(compareBy({ it.distance }, { it.entity.name }))
    }

    override fun findRelatedEntities(entityId: String, depth: Int): List<Entity> = findConnections(entityId, depth).map { it.entity }

    override fun findPath(fromEntityId: String, toEntityId: String, maxDepth: Int): List<Relation> {
        val (distance, via) = walk(fromEntityId, maxDepth, toEntityId)
        if (toEntityId !in distance) return emptyList()
        val path = mutableListOf<String>()
        var node = toEntityId
        while (node != fromEntityId) {
            val step = via.getValue(node)
            path += step.relationId
            node = if (step.subjectId == node) step.objectId else step.subjectId
        }
        val byId = relationsById(path)
        return path.reversed().map { byId.getValue(it) }
    }

    private fun entitiesById(ids: Collection<String>): Map<String, Entity> = database.withConnection { connection ->
        connection.prepareStatement("SELECT $entityColumns FROM $schema.entities e WHERE e.id = ANY(?)").use { st ->
            st.setArray(1, connection.createArrayOf("text", ids.toTypedArray()))
            st.executeQuery().use { rows -> buildMap { while (rows.next()) entity(rows).let { put(it.id, it) } } }
        }
    }

    private fun relationsById(ids: Collection<String>): Map<String, Relation> = database.withConnection { connection ->
        connection.prepareStatement("SELECT * FROM $schema.relations WHERE id = ANY(?)").use { st ->
            st.setArray(1, connection.createArrayOf("text", ids.toTypedArray()))
            st.executeQuery().use { rows -> buildMap { while (rows.next()) relation(rows).let { put(it.id, it) } } }
        }
    }

    override fun findDocuments(entityId: String): List<String> = database.withConnection { connection ->
        connection.prepareStatement("SELECT DISTINCT document_id FROM $schema.entity_mentions WHERE entity_id = ? ORDER BY 1").use { st ->
            st.setString(1, entityId)
            st.executeQuery().use { rows -> buildList { while (rows.next()) add(rows.getString(1)) } }
        }
    }

    override fun findCandidateLinks(entityId: String): List<CandidateLink> = database.withConnection { connection ->
        connection.prepareStatement("SELECT * FROM $schema.entity_candidate_links WHERE entity_a = ? OR entity_b = ? ORDER BY score DESC, entity_a, entity_b").use { st ->
            st.setString(1, entityId); st.setString(2, entityId)
            st.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) add(
                        CandidateLink(rows.getString("entity_a"), rows.getString("entity_b"), rows.getDouble("score"), rows.getString("method"), rows.getString("reason"), CandidateStatus.valueOf(rows.getString("status"))),
                    )
                }
            }
        }
    }

    override fun findContradictions(): List<Contradiction> {
        val functional = database.withConnection { connection ->
            connection.createStatement().use { s ->
                s.executeQuery(
                    """
                    SELECT r.* FROM $schema.relations r JOIN $schema.relation_types t ON t.id = r.relation_type_id
                    WHERE t.functional AND r.object_entity_id IS NULL ORDER BY r.id
                    """.trimIndent(),
                ).use { rows -> buildList { while (rows.next()) add(relation(rows)) } }
            }
        }
        // Alleen waarden met een jaartal tellen: "jachtopzienerwoning" en "twee perioden" zijn beschrijvingen, geen concurrerende jaartallen.
        val groups = functional.filter { yearOf(it) != null }.groupBy { it.subjectId to it.typeId }
            .filter { (_, relations) -> relations.map { valueKey(it) }.distinct().size > 1 }
        if (groups.isEmpty()) return emptyList()
        val entities = entitiesById(groups.keys.map { it.first }.toSet())
        return groups.map { (key, relations) ->
            val claims = relations.map { relation ->
                val evidence = findEvidence(relation.id)
                Claim(relation.id, relation.objectValue.orEmpty(), evidence.map { it.documentId }.distinct(), evidence.map { it.evidence })
            }
            Contradiction(entities.getValue(key.first), key.second, claims)
        }.sortedBy { it.subject.id }
    }

    // Twee bewoordingen van dezelfde datum ("7 juni 1862" en "07-06-1862") zijn gelijk als het jaar gelijk is.
    private fun valueKey(relation: Relation): String = yearOf(relation)?.toString() ?: normalizer.key(relation.objectValue.orEmpty())

    private fun yearOf(relation: Relation): Int? {
        relation.year?.let { return it }
        val years = Regex("\\b\\d{4}\\b").findAll(relation.objectValue.orEmpty()).map { it.value.toInt() }.toList()
        return years.singleOrNull()
    }
}
