package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.analysis.ExtractedFact
import nl.robbertvdzon.hkh.zoek.graph.Entity
import nl.robbertvdzon.hkh.zoek.graph.EntityResolver
import nl.robbertvdzon.hkh.zoek.graph.Evidence
import nl.robbertvdzon.hkh.zoek.graph.FactRecord
import nl.robbertvdzon.hkh.zoek.graph.GraphBuildReport
import nl.robbertvdzon.hkh.zoek.graph.GraphBuilder
import nl.robbertvdzon.hkh.zoek.graph.GraphContent
import nl.robbertvdzon.hkh.zoek.graph.CandidateLink
import nl.robbertvdzon.hkh.zoek.graph.Mention
import nl.robbertvdzon.hkh.zoek.graph.MentionRecord
import nl.robbertvdzon.hkh.zoek.graph.MentionRole
import nl.robbertvdzon.hkh.zoek.graph.ObjectKind
import nl.robbertvdzon.hkh.zoek.graph.Ontology
import nl.robbertvdzon.hkh.zoek.graph.Relation
import nl.robbertvdzon.hkh.zoek.graph.RelationType

// Zet de feiten van R7 om in entiteiten en relaties: relatietype bepalen, namen typeren, namen koppelen (EntityResolver),
// dezelfde bewering uit meerdere bronnen samenvoegen tot één relatie met meerdere bewijsstukken.
class DefaultGraphBuilder(
    private val ontology: Ontology,
    private val normalizer: NameNormalizer,
    private val typer: EntityTyper,
    private val resolver: EntityResolver,
) : GraphBuilder {

    override fun build(analyses: Map<String, DocumentAnalysis>): GraphContent {
        val started = System.nanoTime()
        val mentions = mutableListOf<MentionRecord>()
        val facts = mutableListOf<FactRecord>()
        var skipped = 0
        var coerced = 0
        var factCount = 0

        analyses.toSortedMap().forEach { (documentId, analysis) ->
            analysis.facts.forEachIndexed { factIndex, fact ->
                factCount++
                if (ValueShape.isValue(fact.subject) || fact.subject.isBlank() || fact.objectValue.isBlank()) { skipped++; return@forEachIndexed }
                val relationType = classify(fact.relation)
                val subject = addMention(mentions, documentId, MentionRole.SUBJECT, fact.subject, relationType.domainType)

                val objectIsValue = relationType.objectKind == ObjectKind.VALUE || ValueShape.isValue(fact.objectValue)
                if (relationType.objectKind == ObjectKind.ENTITY && objectIsValue) coerced++
                val objectMention = if (objectIsValue) null else addMention(mentions, documentId, MentionRole.OBJECT, fact.objectValue, relationType.rangeType)
                facts += FactRecord(
                    documentId, factIndex, relationType, fact.relation.trim(), subject, objectMention,
                    if (objectMention == null) fact.objectValue.trim() else null, fact.year, fact.certainty, fact.evidence,
                )
            }
        }

        val resolution = resolver.resolve(mentions, facts)
        val entityIds = resolution.entities.associate { it.index to "E%05d".format(it.index + 1) }
        val entities = resolution.entities.map { Entity(entityIds.getValue(it.index), it.typeId, it.name, it.reviewStatus, it.documentIds.size, it.note) }
        val aliases = resolution.entities.flatMap { draft -> draft.aliases.map { it.copy(entityId = entityIds.getValue(draft.index)) } }
        val mentionEntities = mentions.associate { it.id to entityIds.getValue(resolution.entityOfMention.getValue(it.id)) }

        // Dezelfde bewering (onderwerp, relatietype, object of waarde en periode) uit meerdere bronnen is één relatie.
        data class Key(val subject: String, val type: String, val target: String, val from: Int?, val until: Int?, val text: String)
        val grouped = linkedMapOf<Key, MutableList<FactRecord>>()
        facts.forEach { fact ->
            val subject = mentionEntities.getValue(fact.subjectMention)
            val target = fact.objectMention?.let { "e:" + mentionEntities.getValue(it) } ?: "v:" + normalizer.key(fact.objectValue.orEmpty())
            if (target == "e:$subject") return@forEach
            val (from, until) = period(fact)
            val text = if (fact.relationType.id == "OVERIG") normalizer.key(fact.relationText) else ""
            grouped.getOrPut(Key(subject, fact.relationType.id, target, from, until, text)) { mutableListOf() } += fact
        }

        val relations = mutableListOf<Relation>()
        val evidence = mutableListOf<Evidence>()
        grouped.entries.forEachIndexed { index, (key, group) ->
            val relationId = "R%05d".format(index + 1)
            val first = group.first()
            relations += Relation(
                relationId, key.subject, key.type, first.objectMention?.let { mentionEntities.getValue(it) }, first.objectValue, first.relationText,
                first.year, key.from, key.until, group.map { it.certainty }.minByOrNull { certaintyRank(it) } ?: first.certainty, group.size,
            )
            group.forEachIndexed { i, fact ->
                evidence += Evidence("$relationId-${i + 1}", relationId, fact.documentId, fact.evidence, fact.certainty, fact.year)
            }
        }

        val mentionList = mentions.map {
            Mention("M%05d".format(it.id + 1), it.documentId, it.role, it.rawName, mentionEntities.getValue(it.id), resolution.resolutionOfMention.getValue(it.id))
        }
        val candidates = resolution.candidates.map {
            CandidateLink(entityIds.getValue(it.entityA), entityIds.getValue(it.entityB), it.score, it.method, it.reason, it.status)
        }
        val report = GraphBuildReport(
            documents = analyses.size, facts = factCount, skippedFacts = skipped, objectsCoercedToValue = coerced,
            relationsByType = relations.groupingBy { it.typeId }.eachCount().toSortedMap(),
            entitiesByType = entities.groupingBy { it.typeId }.eachCount().toSortedMap(),
            milliseconds = (System.nanoTime() - started) / 1_000_000,
        )
        return GraphContent(entities, aliases, relations, evidence, mentionList, candidates, report)
    }

    // De relatietekst uit de bron naar een type uit de ontologie; wat nergens past is OVERIG (de tekst blijft bewaard).
    fun classify(relationText: String): RelationType {
        val lower = relationText.lowercase().trim()
        val rule = ontology.relationRules.firstOrNull { it.pattern.containsMatchIn(lower) }
        return ontology.relationTypes.getValue(rule?.typeId ?: "OVERIG")
    }

    private fun addMention(mentions: MutableList<MentionRecord>, documentId: String, role: MentionRole, raw: String, hint: String?): Int {
        val clean = normalizer.clean(raw)
        val typed = typer.type(clean, hint)
        val id = mentions.size
        mentions += MentionRecord(id, documentId, role, raw.trim(), clean.display, clean.key, typed.typeId, typed.properName, clean.extraAliases)
        return id
    }

    // Een toestand met een jaartal begint dat jaar, behalve na "tot": dan eindigt hij. Een levensperiode ("1862-1930") heeft beide.
    private fun period(fact: FactRecord): Pair<Int?, Int?> {
        val type = fact.relationType
        if (type.id == "LEVENSPERIODE") {
            Regex("(\\d{4})\\D+(\\d{4})").find(fact.objectValue.orEmpty())?.let { return it.groupValues[1].toInt() to it.groupValues[2].toInt() }
        }
        val year = fact.year ?: return null to null
        if (!type.stateful) return null to null
        val text = (fact.relationText + " " + fact.objectValue.orEmpty()).lowercase()
        return if (Regex("\\btot\\b|\\bt/m\\b|tot en met|eindigde").containsMatchIn(text)) null to year else year to null
    }

    private fun certaintyRank(certainty: String) = when (certainty) { "certain" -> 0; "approximate" -> 1; else -> 2 }
}
