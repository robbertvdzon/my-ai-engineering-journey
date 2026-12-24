package nl.robbertvdzon.hkh.zoek.analysis

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

// Een modelvariant van de benchmark (A–D).
data class AnalysisVariant(
    val id: String,
    val description: String,
    val provider: String,
    val model: String,
)

data class AnalysisSettings(
    val promptVersion: String,
    val variants: List<AnalysisVariant>,
    // Hoeveel tekens van een artikel naar het model gaan.
    val maxCharacters: Int,
    val schema: String,
    val testSetFile: String,
    val exactQuestionsFile: String,
    val broadQuestionsFile: String,
    val goldFactsFile: String,
) {
    fun variant(id: String) = variants.firstOrNull { it.id == id } ?: error("Onbekende modelvariant '$id'")
}

private const val PREFIX = "analyse.variant."

// analyse.variant.A=beschrijving;aanbieder;model
fun loadAnalysisSettings(): AnalysisSettings {
    val properties = loadProperties("/zoekproeftuin.properties")
    val variants = properties.stringPropertyNames().filter { it.startsWith(PREFIX) }.sorted().map { key ->
        val (description, provider, model) = properties.getProperty(key).split(';').map { it.trim() }
        AnalysisVariant(key.removePrefix(PREFIX), description, provider, model)
    }
    return AnalysisSettings(
        promptVersion = properties.setting("analyse.prompt.versie"),
        variants = variants,
        maxCharacters = properties.setting("analyse.max.tekens").toInt(),
        schema = properties.setting("analyse.schema", "ZOEK_ANALYSE_SCHEMA"),
        testSetFile = properties.setting("analyse.proefset"),
        exactQuestionsFile = properties.setting("analyse.vragen.exact"),
        broadQuestionsFile = properties.setting("analyse.vragen.breed"),
        goldFactsFile = properties.setting("analyse.gouden.feiten"),
    )
}
