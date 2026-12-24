package nl.robbertvdzon.hkh.zoek.archive.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.archive.ArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.ArchiveSettings
import nl.robbertvdzon.hkh.zoek.archive.CollectionColumns
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.Path

private val LINE_BREAK = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)

// Leest tab-gescheiden bestanden (één per collectie, eerste regel is de kopregel) en kiest de eerste
// `perCollection` beschreven records van elke collectie, in bestandsvolgorde. Er is dus geen toeval en geen oordeel:
// dezelfde bestanden geven altijd dezelfde selectie.
// Alle kolomnummers en de codering staan in bronmateriaal.properties, deze klasse kent geen enkele collectie bij naam.
class TsvArchiveLoader(private val settings: ArchiveSettings) : ArchiveLoader {

    override fun load(): List<Document> = settings.collections.flatMap { load(it) }

    private fun load(collection: CollectionColumns): List<Document> {
        val file = locate("${collection.name}.txt")
        val lines = Files.readAllLines(file, Charset.forName(settings.charset))
        return lines.drop(1) // kopregel
            .map { it.split('\t') }
            .mapNotNull { toDocument(collection, it) }
            .take(settings.perCollection)
    }

    private fun toDocument(collection: CollectionColumns, columns: List<String>): Document? {
        fun value(index: Int) = columns.getOrNull(index).orEmpty().replace(LINE_BREAK, " ").trim()

        val title = collection.titleColumns.map { value(it) }.filter { it.isNotEmpty() }.joinToString(" ")
        // Zonder titel, of met de standaardtekst voor een nog niet beschreven record, valt er niets te zoeken.
        if (title.isEmpty() || title.startsWith(settings.emptyTitlePrefix)) return null

        val number = value(collection.numberColumn)
        if (number.isEmpty()) return null

        val text = (listOf(title) + collection.textColumns.map { value(it) }.filter { it.isNotEmpty() }).joinToString("\n")
        return Document(
            // Collectie en origineel recordnummer blijven bewaard, zodat elk resultaat naar de bron terug te voeren is.
            id = "${collection.name}/$number",
            titel = title,
            publicatiedatum = value(collection.dateColumn),
            tekst = text,
        )
    }

    // De map is relatief aan de plek waar het programma gestart wordt; vanuit de repository-root of de moduleroot.
    private fun locate(fileName: String): Path {
        val candidates = listOf(
            Path.of(settings.directory, fileName),
            Path.of("module-3", "hkh-zoekproeftuin", settings.directory, fileName),
        )
        return candidates.firstOrNull { Files.isRegularFile(it) }
            ?: error("Bronbestand $fileName niet gevonden. Gezocht in: ${candidates.joinToString()}")
    }
}
