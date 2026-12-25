package nl.robbertvdzon.hkh.zoek.route

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.SearchResult
import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting
import java.util.Properties

// De vier zoekroutes van R9p.
enum class QueryRoute {
    // Specifiek feit over een benoemde entiteit: antwoord uit de knowledge graph, met bronverwijzing.
    GRAPH_FACT,
    // Verbinding tussen twee entiteiten: kortste pad in de knowledge graph.
    GRAPH_PATH,
    // Documenten, namen en adressen: hybrid search.
    HYBRID,
    // Brede historische vraag: hybrid search, daarna een taalmodel dat een antwoord schrijft (dat laatste valt buiten deze module).
    HYBRID_RAG,
}

data class RoutingDecision(val route: QueryRoute, val reason: String)

// Kiest per vraag de route. Alleen de vraag zelf telt; de graph wordt hier niet geraadpleegd.
interface QueryRouter {
    fun route(query: SearchQuery): RoutingDecision
}

// Een feit uit de graph met de bronnen waar het uit komt.
data class GraphFact(val text: String, val relationId: String, val documentIds: List<String>, val evidence: String)

// Zoekt feiten in de knowledge graph bij de entiteiten die in een vraag genoemd worden.
interface GraphFactFinder {
    // Feiten over de entiteiten in de vraag; leeg als er geen entiteit herkend wordt.
    fun findFacts(query: SearchQuery): List<GraphFact>
    // Feiten langs het kortste pad tussen twee entiteiten uit de vraag; leeg bij minder dan twee entiteiten of zonder pad.
    fun findConnection(query: SearchQuery): List<GraphFact>
}

data class RoutedAnswer(
    val decision: RoutingDecision,
    // De route die uiteindelijk gebruikt is: een graph-route zonder uitkomst valt terug op HYBRID.
    val usedRoute: QueryRoute,
    val results: List<SearchResult>,
    val facts: List<GraphFact>,
    // Moet er nog een antwoord geschreven worden (route HYBRID_RAG)? Dat doet de aanroeper met RagService.
    val generationRequired: Boolean,
    val elapsedMs: Double,
) {
    val fellBack: Boolean get() = usedRoute != decision.route
}

interface RoutedSearch {
    fun answer(query: SearchQuery): RoutedAnswer
}

// De regels staan in zoekproeftuin.properties (router.*), als reguliere expressies zonder hoofdletterverschil.
data class RouterSettings(
    val connection: Regex,
    val documents: Regex,
    val fact: Regex,
    val broad: Regex,
    // Hoofdletterwoorden die geen entiteit zijn (plaatsnamen waar het hele archief over gaat).
    val ignoredNames: Set<String>,
)

fun loadRouterSettings(properties: Properties = loadProperties("/zoekproeftuin.properties")): RouterSettings {
    fun rule(key: String) = Regex(properties.setting(key), RegexOption.IGNORE_CASE)
    return RouterSettings(
        connection = rule("router.regel.verbinding"),
        documents = rule("router.regel.documenten"),
        fact = rule("router.regel.feit"),
        broad = rule("router.regel.breed"),
        ignoredNames = properties.setting("router.negeer.namen").split(',').map { it.trim().lowercase() }.toSet(),
    )
}
