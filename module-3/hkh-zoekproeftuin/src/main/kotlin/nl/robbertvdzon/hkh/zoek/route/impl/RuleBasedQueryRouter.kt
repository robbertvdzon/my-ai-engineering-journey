package nl.robbertvdzon.hkh.zoek.route.impl

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.route.QueryRoute
import nl.robbertvdzon.hkh.zoek.route.QueryRouter
import nl.robbertvdzon.hkh.zoek.route.RouterSettings
import nl.robbertvdzon.hkh.zoek.route.RoutingDecision

// Eenvoudige regels, in deze volgorde (de eerste die past wint):
//  1. twee namen en een woord als "verbonden" of "tussen ... en"  -> GRAPH_PATH
//  2. foto's, documenten, adressen of een straat met huisnummer  -> HYBRID
//  3. een feitvraag (wanneer, waar, wie, ...) over een benoemde entiteit -> GRAPH_FACT
//  4. een brede vraag (hoe, waarom, geschiedenis, geen eigennaam) -> HYBRID_RAG
//  5. anders -> HYBRID, de veilige middenweg.
// Een naam is een woord met een hoofdletter dat niet het eerste woord is (en geen plaatsnaam uit router.negeer.namen).
class RuleBasedQueryRouter(private val settings: RouterSettings) : QueryRouter {

    override fun route(query: SearchQuery): RoutingDecision {
        val question = query.vraag.trim()
        val names = namesIn(question)
        return when {
            names.size >= 2 && settings.connection.containsMatchIn(question) -> RoutingDecision(QueryRoute.GRAPH_PATH, "twee namen (${names.joinToString()}) en een verbindingswoord")
            settings.documents.containsMatchIn(question) -> RoutingDecision(QueryRoute.HYBRID, "vraag om documenten, foto's of een adres")
            names.isNotEmpty() && settings.fact.containsMatchIn(question) -> RoutingDecision(QueryRoute.GRAPH_FACT, "feitvraag over ${names.first()}")
            names.isEmpty() && settings.broad.containsMatchIn(question) -> RoutingDecision(QueryRoute.HYBRID_RAG, "brede vraag zonder eigennaam")
            else -> RoutingDecision(QueryRoute.HYBRID, "geen duidelijke regel")
        }
    }

    // Aaneengesloten hoofdletterwoorden tellen als één naam ("Izaak Jan Kranendonk"), voorvoegsels (van, de) tussen twee hoofdletterwoorden horen erbij.
    private fun namesIn(question: String): List<String> {
        val words = question.split(Regex("[^\\p{L}\\p{N}.'-]+")).map { it.trim('.', '-', '\'') }.filter { it.isNotEmpty() }
        val names = mutableListOf<String>()
        var current = mutableListOf<String>()
        fun flush() { if (current.isNotEmpty()) names += current.joinToString(" "); current = mutableListOf() }
        words.forEachIndexed { index, word ->
            val capital = word.first().isUpperCase() && index > 0 && word.lowercase() !in settings.ignoredNames && !settings.ignoredNames.any { word.lowercase().startsWith(it) }
            val particle = word.lowercase() in PARTICLES && current.isNotEmpty() && words.getOrNull(index + 1)?.first()?.isUpperCase() == true
            if (capital || particle) current += word else flush()
        }
        flush()
        return names
    }

    private companion object { val PARTICLES = setOf("van", "de", "der", "den", "ten", "ter", "te") }
}
