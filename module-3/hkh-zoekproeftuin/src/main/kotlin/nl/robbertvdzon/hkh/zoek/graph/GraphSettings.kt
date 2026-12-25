package nl.robbertvdzon.hkh.zoek.graph

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

data class GraphSettings(
    val schema: String,
    // De letter van de analysevariant (A–D) waaruit de graph wordt gebouwd.
    val analysisVariant: String,
    val entityTypesResource: String,
    val relationTypesResource: String,
    val locationsResource: String,
    val titles: List<String>,
    val particles: List<String>,
    val articles: List<String>,
    val maxNameWords: Int,
    val fuzzyThreshold: Double,
    val fuzzyTypes: Set<String>,
    val searchThreshold: Double,
    val ignoredTypes: Set<String>,
    val hubMaximum: Int,
    val searchWeight: Double,
    val hybridVariant: String,
    val stopwords: Set<String>,
    val questionsFile: String,
)

fun loadGraphSettings(): GraphSettings {
    val properties = loadProperties("/zoekproeftuin.properties")
    fun list(key: String) = properties.setting(key).split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    return GraphSettings(
        schema = properties.setting("graaf.schema", "ZOEK_GRAAF_SCHEMA"),
        analysisVariant = properties.setting("graaf.analyse.variant", "ZOEK_GRAAF_ANALYSE"),
        entityTypesResource = properties.setting("graaf.ontologie.entiteiten"),
        relationTypesResource = properties.setting("graaf.ontologie.relaties"),
        locationsResource = properties.setting("graaf.ontologie.locaties"),
        titles = list("graaf.titels"),
        particles = list("graaf.partikels"),
        articles = list("graaf.artikelen"),
        maxNameWords = properties.setting("graaf.naam.max.woorden").toInt(),
        fuzzyThreshold = properties.setting("graaf.fuzzy.drempel").toDouble(),
        fuzzyTypes = properties.setting("graaf.fuzzy.typen").split(',').map { it.trim() }.toSet(),
        searchThreshold = properties.setting("graaf.zoek.drempel").toDouble(),
        ignoredTypes = properties.setting("graaf.zoek.negeer.typen").split(',').map { it.trim() }.toSet(),
        hubMaximum = properties.setting("graaf.hub.maximum").toInt(),
        searchWeight = properties.setting("graaf.zoek.gewicht").toDouble(),
        hybridVariant = properties.setting("graaf.zoek.hybride.variant"),
        questionsFile = properties.setting("graaf.vragen"),
        stopwords = properties.setting("cli.stopwoorden").split(',').map { it.trim().lowercase() }.toSet(),
    )
}
