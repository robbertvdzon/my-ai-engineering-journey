package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.graph.CandidateDraft
import nl.robbertvdzon.hkh.zoek.graph.CandidateStatus
import nl.robbertvdzon.hkh.zoek.graph.EntityAlias
import nl.robbertvdzon.hkh.zoek.graph.EntityDraft
import nl.robbertvdzon.hkh.zoek.graph.EntityResolver
import nl.robbertvdzon.hkh.zoek.graph.FactRecord
import nl.robbertvdzon.hkh.zoek.graph.MentionRecord
import nl.robbertvdzon.hkh.zoek.graph.MentionResolution
import nl.robbertvdzon.hkh.zoek.graph.Ontology
import nl.robbertvdzon.hkh.zoek.graph.ResolutionResult
import nl.robbertvdzon.hkh.zoek.graph.ReviewStatus

// Entity resolution met eenvoudige regels, in vier stappen:
//  1. Binnen één bron is dezelfde naam dezelfde entiteit, en een korte vorm ("Henneman", "N. Henneman") hoort bij de ene volledige
//     naam die erbij past. Past er meer dan één, dan blijft het apart.
//  2. Bekende locaties worden overal aan dezelfde entiteit gekoppeld.
//  3. Eigennamen van gebouwen, straten, adressen en organisaties met dezelfde naam zijn dezelfde entiteit. Algemene woorden ("de foto")
//     worden nooit op naam gekoppeld.
//  4. Personen met dezelfde naam in verschillende bronnen zijn afzonderlijke entiteiten, tenzij er bevestigend bewijs is
//     (dezelfde geboortedatum, hetzelfde beroep, hetzelfde adres) en geen tegenbewijs (een andere geboortedatum). Twijfel wordt een
//     kandidaatkoppeling; tegenbewijs een afgewezen kandidaat, zodat het verschil bewaard blijft.
class RuleBasedEntityResolver(
    private val ontology: Ontology,
    private val persons: PersonNameParser,
    private val normalizer: NameNormalizer,
    private val typer: EntityTyper,
) : EntityResolver {

    override fun resolve(mentions: List<MentionRecord>, facts: List<FactRecord>): ResolutionResult = Run(mentions, facts).execute()

    private inner class Run(private val mentions: List<MentionRecord>, private val facts: List<FactRecord>) {
        private val parent = IntArray(mentions.size) { it }
        private val partialMentions = mutableSetOf<Int>()
        private val crossDocumentMerged = mutableSetOf<Int>()
        private val pendingCandidates = mutableListOf<PendingCandidate>()

        private fun find(x: Int): Int {
            var root = x
            while (parent[root] != root) root = parent[root]
            var node = x
            while (parent[node] != root) { val next = parent[node]; parent[node] = root; node = next }
            return root
        }

        // De kleinste id wordt de wortel, zodat de uitkomst niet afhangt van de volgorde van samenvoegen.
        private fun union(a: Int, b: Int, note: String? = null): Int {
            val ra = find(a)
            val rb = find(b)
            if (ra == rb) return ra
            val (low, high) = if (ra < rb) ra to rb else rb to ra
            parent[high] = low
            clusterCache = null
            val merged = notes.remove(high).orEmpty() + notes[low].orEmpty() + listOfNotNull(note)
            if (merged.isNotEmpty()) notes[low] = merged.distinct().toMutableList()
            return low
        }

        // Waarom een cluster is samengevoegd, per wortel. Komt in het veld `note` van de entiteit.
        private val notes = mutableMapOf<Int, MutableList<String>>()
        private var clusterCache: Map<Int, List<Int>>? = null

        private fun clusters(): Map<Int, List<Int>> =
            clusterCache ?: mentions.indices.groupBy { find(it) }.toSortedMap().also { clusterCache = it }

        fun execute(): ResolutionResult {
            mergeWithinDocuments()
            mergePersonShortForms()
            mergeKnownLocations()
            mergeProperNames()
            mergePersons()
            return buildResult()
        }

        // ---- gedeelde hulpfuncties op een cluster (een lijst vermeldingen) ----

        private fun typeOf(members: List<Int>): String {
            val counts = members.map { mentions[it].typeId }.filter { it != "ONBEKEND" }.groupingBy { it }.eachCount()
            if (counts.isEmpty()) return "ONBEKEND"
            return counts.entries.sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenByDescending { ontology.ancestors(it.key).size }
                    .thenBy { it.key },
            ).first().key
        }

        private fun displayOf(members: List<Int>, type: String): String {
            val names = members.map { mentions[it].displayName }
            if (type == "PERSOON") {
                return names.maxWithOrNull(compareBy<String> { it.split(' ').size }.thenBy { it.length }.thenByDescending { it })!!
            }
            return names.groupingBy { it }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).first().key
        }

        private fun documentsOf(members: List<Int>) = members.map { mentions[it].documentId }.toSet()
        private fun properOf(members: List<Int>) = members.any { mentions[it].properName }
        private fun keyOf(members: List<Int>) = normalizer.key(displayOf(members, typeOf(members)))
        private fun compatibleTypes(a: String, b: String) = a == b || ontology.isEntityType(a, b) || ontology.isEntityType(b, a)

        // ---- stap 1: binnen één bron ----

        private fun mergeWithinDocuments() {
            mentions.indices.filter { mentions[it].key.isNotEmpty() }
                .groupBy { mentions[it].documentId to mentions[it].key }
                .values.forEach { group -> group.drop(1).forEach { union(group.first(), it) } }
        }

        private fun mergePersonShortForms() {
            val byDocument = clusters().entries.groupBy { documentsOf(it.value).single() }
            byDocument.values.forEach { entries ->
                val infos = entries.mapNotNull { (root, members) ->
                    val type = typeOf(members)
                    val display = displayOf(members, type)
                    val single = !display.contains(' ') && display.firstOrNull()?.isUpperCase() == true
                    if (type != "PERSOON" && !(type == "ONBEKEND" && single)) return@mapNotNull null
                    persons.parse(display, allowSurnameOnly = true)?.let { PersonInfo(root, display, it) }
                }
                val full = infos.filter { it.name.hasFullGivenName }
                // Een korte vorm hoort bij de ene volledige naam die erbij past; bij meer of geen blijft hij apart.
                infos.filter { !it.name.hasFullGivenName }.forEach { partial ->
                    val fits = full.filter { persons.match(partial.name, it.name).let { m -> m == PersonMatch.COMPATIBLE || m == PersonMatch.SURNAME_ONLY } }
                    if (fits.size == 1) {
                        clusters()[partial.root]?.let { partialMentions += it }
                        union(partial.root, fits.single().root, "korte naamvorm bij de volledige naam in dezelfde bron")
                    }
                }
                // Twee volledige naamvormen die bij elkaar passen (Gerard en Gerardus van Tunen) zijn dezelfde persoon.
                val remaining = full.filter { clusters().containsKey(it.root) }.sortedBy { it.root }
                for (i in remaining.indices) for (j in i + 1 until remaining.size) {
                    if (find(remaining[i].root) != find(remaining[j].root) &&
                        persons.match(remaining[i].name, remaining[j].name) == PersonMatch.COMPATIBLE
                    ) {
                        clusters()[remaining[j].root]?.let { partialMentions += it }
                        union(remaining[i].root, remaining[j].root, "twee schrijfwijzen van dezelfde naam in dezelfde bron")
                    }
                }
            }
        }

        // ---- stap 2: bekende locaties ----

        private fun mergeKnownLocations() {
            clusters().values.mapNotNull { members ->
                members.map { typer.canonicalLocation(mentions[it].key) }.firstOrNull { it != null }?.let { it to members }
            }.groupBy({ it.first }, { it.second }).values.forEach { group ->
                val roots = group.map { find(it.first()) }.distinct()
                if (roots.size > 1) group.flatten().let { crossDocumentMerged += it }
                roots.drop(1).forEach { union(roots.first(), it, "bekende locatie") }
            }
        }

        // ---- stap 3: eigennamen die geen persoon zijn ----

        private fun mergeProperNames() {
            val candidates = clusters().entries.filter { (_, members) ->
                val type = typeOf(members)
                type != "PERSOON" && type != "ONBEKEND" && type != "PLAATS" && properOf(members)
            }.groupBy { keyOf(it.value) }
            candidates.values.forEach { group ->
                val representatives = mutableListOf<Int>()
                group.sortedBy { it.key }.forEach { (root, members) ->
                    val type = typeOf(members)
                    val target = representatives.firstOrNull { compatibleTypes(typeOf(clusters()[find(it)] ?: return@firstOrNull false), type) }
                    if (target == null) {
                        representatives += root
                    } else {
                        crossDocumentMerged += members
                        crossDocumentMerged += clusters().getValue(find(target))
                        union(target, root, "dezelfde eigennaam in verschillende bronnen")
                    }
                }
            }
        }

        // ---- stap 4: personen ----

        private fun valueKey(fact: FactRecord): String? {
            val text = (fact.year?.toString() ?: fact.objectValue)?.let { normalizer.key(it) } ?: return null
            return text.ifEmpty { null }
        }

        private fun personPersonEvidence(): MutableMap<Int, PersonEvidence> {
            val result = mutableMapOf<Int, PersonEvidence>()
            val keyOfRoot = clusters().mapValues { keyOf(it.value) }
            fun evidenceOf(root: Int) = result.getOrPut(root) { PersonEvidence() }
            facts.filter { it.relationType.confirming }.forEach { fact ->
                val subject = find(fact.subjectMention)
                val objectRoot = fact.objectMention?.let { find(it) }
                val signature = if (objectRoot != null) "${fact.relationType.id}|e|${keyOfRoot[objectRoot]}" else valueKey(fact)?.let { "${fact.relationType.id}|v|$it" }
                if (signature != null) evidenceOf(subject).signatures += signature
                if (objectRoot != null) evidenceOf(objectRoot).signatures += "${fact.relationType.id}|inv|${keyOfRoot[subject]}"
                if (fact.relationType.functional && objectRoot == null) valueKey(fact)?.let {
                    evidenceOf(subject).functionalValues.getOrPut(fact.relationType.id) { mutableSetOf() } += it
                }
            }
            return result
        }

        private fun mergePersons() {
            val evidence = personPersonEvidence()
            val personClusters = clusters().entries.filter { typeOf(it.value) == "PERSOON" }
                .mapNotNull { (root, members) -> persons.parse(displayOf(members, "PERSOON"), allowSurnameOnly = true)?.let { PersonInfo(root, displayOf(members, "PERSOON"), it) } }
            personClusters.groupBy { it.name.surnameKey }.toSortedMap().values.forEach { bucket ->
                if (bucket.size > BUCKET_LIMIT) return@forEach
                val ordered = bucket.sortedBy { it.root }
                for (i in ordered.indices) for (j in i + 1 until ordered.size) {
                    val a = ordered[i]
                    val b = ordered[j]
                    val ra = find(a.root)
                    val rb = find(b.root)
                    if (ra == rb) continue
                    val membersA = clusters().getValue(ra)
                    val membersB = clusters().getValue(rb)
                    // Twee verschillende vermeldingen in dezelfde bron zijn verschillende personen.
                    if (documentsOf(membersA).intersect(documentsOf(membersB)).isNotEmpty()) continue
                    val nameA = persons.parse(displayOf(membersA, "PERSOON"), allowSurnameOnly = true) ?: continue
                    val nameB = persons.parse(displayOf(membersB, "PERSOON"), allowSurnameOnly = true) ?: continue
                    val match = persons.match(nameA, nameB)
                    if (match == PersonMatch.NONE) continue
                    val evidenceA = evidence[ra] ?: PersonEvidence()
                    val evidenceB = evidence[rb] ?: PersonEvidence()
                    val shared = evidenceA.signatures.intersect(evidenceB.signatures)
                    val conflict = evidenceA.functionalValues.entries.firstOrNull { (type, values) ->
                        val other = evidenceB.functionalValues[type]
                        other != null && values.intersect(other).isEmpty()
                    }
                    when {
                        conflict != null -> pendingCandidates += PendingCandidate(
                            ra, rb, 0.1, "zelfde naam", "verschillende waarden voor ${conflict.key}: een andere persoon", CandidateStatus.REJECTED,
                        )
                        match == PersonMatch.SURNAME_ONLY -> pendingCandidates += PendingCandidate(
                            ra, rb, 0.3, "alleen achternaam", "alleen de achternaam komt overeen", CandidateStatus.OPEN,
                        )
                        shared.isNotEmpty() -> {
                            crossDocumentMerged += membersA
                            crossDocumentMerged += membersB
                            val label = if (match == PersonMatch.EXACT) "zelfde naam" else "naamvariant"
                            val root = union(ra, rb, "$label en gelijke gegevens (${shared.sorted().take(2).joinToString("; ")})")
                            val merged = PersonEvidence().apply { addAll(evidenceA); addAll(evidenceB) }
                            evidence.remove(ra); evidence.remove(rb)
                            evidence[root] = merged
                        }
                        else -> pendingCandidates += PendingCandidate(
                            ra, rb, if (match == PersonMatch.EXACT) 0.6 else 0.5, if (match == PersonMatch.EXACT) "zelfde naam" else "naamvariant",
                            "geen bevestigend gegeven in beide bronnen", CandidateStatus.OPEN,
                        )
                    }
                }
            }
        }

        // ---- resultaat ----

        private fun buildResult(): ResolutionResult {
            val finalClusters = clusters()
            val entityIndexOfRoot = finalClusters.keys.withIndex().associate { (index, root) -> root to index }

            val candidateDrafts = pendingCandidates.mapNotNull { pending ->
                val a = entityIndexOfRoot.getValue(find(pending.rootA))
                val b = entityIndexOfRoot.getValue(find(pending.rootB))
                if (a == b) null else CandidateDraft(minOf(a, b), maxOf(a, b), pending.score, pending.method, pending.reason, pending.status)
            }.distinctBy { Triple(it.entityA, it.entityB, it.status) }.sortedWith(compareBy({ it.entityA }, { it.entityB }, { it.status }))
            val reviewEntities = candidateDrafts.filter { it.status == CandidateStatus.OPEN }.flatMap { listOf(it.entityA, it.entityB) }.toSet()

            val entities = finalClusters.map { (root, members) ->
                val type = typeOf(members)
                val name = displayOf(members, type)
                val nameKey = normalizer.key(name)
                val aliases = members.flatMap { id ->
                    val mention = mentions[id]
                    val fromDisplay = if (mention.key != nameKey) {
                        listOf(EntityAlias("", mention.displayName, mention.documentId, if (id in partialMentions) "korte of andere naamvorm in dezelfde bron" else "andere schrijfwijze"))
                    } else emptyList()
                    fromDisplay + mention.extraAliases.filter { normalizer.key(it) != nameKey }.map { EntityAlias("", it, mention.documentId, "bijnaam tussen haakjes") }
                }.distinctBy { normalizer.key(it.alias) }
                val index = entityIndexOfRoot.getValue(root)
                EntityDraft(index, type, name, aliases, documentsOf(members), if (index in reviewEntities) ReviewStatus.NEEDS_REVIEW else ReviewStatus.CONFIRMED, notes[root]?.joinToString("; "))
            }

            val entityOfMention = mentions.indices.associateWith { entityIndexOfRoot.getValue(find(it)) }
            val resolutionOfMention = mentions.indices.associateWith { id ->
                val members = finalClusters.getValue(find(id))
                val entityIndex = entityOfMention.getValue(id)
                when {
                    documentsOf(members).size > 1 || id in crossDocumentMerged -> MentionResolution.MERGED
                    entityIndex in reviewEntities -> MentionResolution.NEEDS_REVIEW
                    members.size > 1 -> MentionResolution.SAME_DOCUMENT
                    else -> MentionResolution.NEW
                }
            }
            return ResolutionResult(entities, entityOfMention, resolutionOfMention, candidateDrafts)
        }
    }

    private companion object {
        // Een achternaam met meer personen dan dit (Jansen) wordt niet paarsgewijs vergeleken.
        const val BUCKET_LIMIT = 12
    }
}

private class PersonEvidence {
    val signatures = mutableSetOf<String>()
    val functionalValues = mutableMapOf<String, MutableSet<String>>()
    fun addAll(other: PersonEvidence) {
        signatures += other.signatures
        other.functionalValues.forEach { (type, values) -> functionalValues.getOrPut(type) { mutableSetOf() } += values }
    }
}

private data class PersonInfo(val root: Int, val display: String, val name: PersonName)

private data class PendingCandidate(val rootA: Int, val rootB: Int, val score: Double, val method: String, val reason: String, val status: CandidateStatus)
