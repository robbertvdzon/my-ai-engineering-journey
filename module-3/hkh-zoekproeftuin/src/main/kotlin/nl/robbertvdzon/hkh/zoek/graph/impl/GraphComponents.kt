package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisSettings
import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.analysis.impl.PostgresAnalysisStore
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.graph.GraphBuilder
import nl.robbertvdzon.hkh.zoek.graph.GraphSettings
import nl.robbertvdzon.hkh.zoek.graph.GraphStore
import nl.robbertvdzon.hkh.zoek.graph.KnowledgeGraphService
import nl.robbertvdzon.hkh.zoek.graph.Ontology
import nl.robbertvdzon.hkh.zoek.graph.OntologyInventory
import nl.robbertvdzon.hkh.zoek.graph.QueryEntityLinker

// Zet alle onderdelen van de graph in elkaar. De onderdelen kennen elkaar alleen via interfaces; dit is de enige plek die ze combineert.
class GraphComponents(val settings: GraphSettings, database: Database, schema: String = settings.schema) {
    val ontology: Ontology = TsvOntologyLoader(settings).load()
    val normalizer = NameNormalizer(settings)
    private val persons = PersonNameParser(settings)
    private val typer = EntityTyper(ontology, settings, normalizer, persons)
    val inventory: OntologyInventory = RuleBasedOntologyInventory(ontology, normalizer, typer)
    val builder: GraphBuilder = DefaultGraphBuilder(ontology, normalizer, typer, RuleBasedEntityResolver(ontology, persons, normalizer, typer))
    val store: GraphStore = PostgresGraphStore(database, schema, normalizer)
    val service: KnowledgeGraphService = PostgresKnowledgeGraphService(database, schema, normalizer, settings.hubMaximum)
    val linker: QueryEntityLinker = NgramQueryEntityLinker(service, settings, normalizer, isKnownPlace = { typer.canonicalLocation(it) != null })
}

// De bruikbare analyses van de variant waaruit de graph wordt gebouwd (document-ID naar analyse).
fun loadGraphSourceAnalyses(graphSettings: GraphSettings, analysis: AnalysisSettings, database: Database): Map<String, DocumentAnalysis> {
    val variant = analysis.variant(graphSettings.analysisVariant)
    return PostgresAnalysisStore(database, analysis.schema)
        .loadAll(variant.provider, variant.model, analysis.promptVersion, AnalysisMode.COMBINED)
        .filterValues { it.usable }
        .mapValues { it.value.analysis!! }
}
