package nl.robbertvdzon.hkh.zoek.archive

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

// Welke kolommen van één bronbestand welk onderdeel van een document vormen. Kolomnummers beginnen bij 0.
data class CollectionColumns(
    val name: String,
    val numberColumn: Int,
    val titleColumns: List<Int>,
    val dateColumn: Int,
    val textColumns: List<Int>,
)

data class ArchiveSettings(
    val directory: String,
    val charset: String,
    val perCollection: Int,
    val emptyTitlePrefix: String,
    val collections: List<CollectionColumns>,
    val schema: String,
    val referenceQuestionsFile: String,
)

// De bestandslocatie kan met ZOEK_BRONMATERIAAL worden overschreven.
fun loadArchiveSettings(): ArchiveSettings {
    val properties = loadProperties("/bronmateriaal.properties")
    fun columns(key: String) = properties.setting(key).split(",").map { it.trim().toInt() }

    return ArchiveSettings(
        directory = properties.setting("map", "ZOEK_BRONMATERIAAL"),
        charset = properties.setting("codering"),
        perCollection = properties.setting("selectie.per.collectie").toInt(),
        emptyTitlePrefix = properties.setting("leeg.titel.begint.met"),
        collections = properties.setting("collecties").split(",").map { it.trim() }.map { name ->
            CollectionColumns(
                name = name,
                numberColumn = properties.setting("$name.nummer").toInt(),
                titleColumns = columns("$name.titel"),
                dateColumn = properties.setting("$name.datum").toInt(),
                textColumns = columns("$name.tekst"),
            )
        },
        schema = properties.setting("schema"),
        referenceQuestionsFile = properties.setting("referentievragen"),
    )
}
