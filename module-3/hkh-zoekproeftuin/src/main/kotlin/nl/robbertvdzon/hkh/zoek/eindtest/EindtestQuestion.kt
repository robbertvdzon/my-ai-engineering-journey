package nl.robbertvdzon.hkh.zoek.eindtest

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion

enum class QuestionType {
    FEIT, PERSOON_LOCATIE, BREED, RELATIE,
    // Het archief bevat het antwoord niet: het systeem hoort dat te zeggen.
    ONBEANTWOORDBAAR,
    // Bronnen spreken elkaar tegen: het systeem hoort beide waarden te tonen.
    TEGENSTRIJDIG,
}

// Een vraag van de onafhankelijke eindtest, met vooraf vastgelegde bronnen en referentieantwoord.
data class EindtestQuestion(
    val type: QuestionType,
    val query: SearchQuery,
    val requiredSourceIds: List<String>,
    val referenceAnswer: String,
    val note: String,
) {
    // Is er een bron om op te zoeken? Bij ONBEANTWOORDBAAR niet.
    val hasSources: Boolean get() = requiredSourceIds.isNotEmpty()
    // Dekt de graph (104 geanalyseerde artikelen) deze vraag? De opsteller van de RELATIE-vragen markeert dat in de notitie.
    val graphCovered: Boolean get() = note.contains("graph=ja")
    fun asReferenceQuestion() = ReferenceQuestion(query, requiredSourceIds)
}

interface EindtestLoader {
    fun load(): List<EindtestQuestion>
}
