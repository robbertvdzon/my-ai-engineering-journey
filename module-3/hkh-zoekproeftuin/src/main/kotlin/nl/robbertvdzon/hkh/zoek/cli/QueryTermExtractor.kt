package nl.robbertvdzon.hkh.zoek.cli

// Leidt de zoektermen voor trefwoordzoeken en PostgreSQL af uit een vraag. Vectorzoeken gebruikt de hele vraag.
interface QueryTermExtractor {
    fun extract(question: String): List<String>
}
