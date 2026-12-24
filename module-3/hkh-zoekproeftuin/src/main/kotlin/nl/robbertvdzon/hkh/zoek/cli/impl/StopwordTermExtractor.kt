package nl.robbertvdzon.hkh.zoek.cli.impl

import nl.robbertvdzon.hkh.zoek.cli.QueryTermExtractor

// Haalt leestekens en stopwoorden weg; wat overblijft zijn de zoektermen. Bewust simpel: geen stemming, geen herschrijven.
class StopwordTermExtractor(private val stopwords: Set<String>) : QueryTermExtractor {

    override fun extract(question: String): List<String> =
        question.split(Regex("[^\\p{L}\\p{N}-]+"))
            .map { it.trim('-') }
            .filter { it.isNotEmpty() && it.lowercase() !in stopwords }
            .distinct()
}
