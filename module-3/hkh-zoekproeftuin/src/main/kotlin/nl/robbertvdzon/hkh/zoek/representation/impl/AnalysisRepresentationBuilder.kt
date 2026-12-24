package nl.robbertvdzon.hkh.zoek.representation.impl

import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis
import nl.robbertvdzon.hkh.zoek.analysis.ExtractedFact
import nl.robbertvdzon.hkh.zoek.representation.Representation
import nl.robbertvdzon.hkh.zoek.representation.RepresentationBuilder

class AnalysisRepresentationBuilder : RepresentationBuilder {

    override fun build(representation: Representation, analysis: DocumentAnalysis): List<String> = when (representation) {
        Representation.ORIGINAL -> error("De originele tekst komt niet uit een analyse")
        Representation.SUMMARY -> listOf(analysis.summary)
        Representation.TOPICS -> analysis.topics.map { "${it.topic}: ${it.summary}" }
        Representation.FACTS -> analysis.facts.map { statement(it) }
        Representation.FACTS_WITH_EVIDENCE -> analysis.facts.map { "${statement(it)}. ${it.evidence}" }
    }

    // Het feit als korte zin. Onzekerheid blijft zichtbaar, zodat een vermoeden niet als vaststaand feit wordt gevonden.
    private fun statement(fact: ExtractedFact): String {
        val year = fact.year?.let { " ($it)" }.orEmpty()
        val certainty = when (fact.certainty) {
            "approximate" -> " (bij benadering)"
            "uncertain" -> " (onzeker)"
            else -> ""
        }
        return listOf(fact.subject, fact.relation, fact.objectValue).filter { it.isNotBlank() }.joinToString(" ") + year + certainty
    }
}
