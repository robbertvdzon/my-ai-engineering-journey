package nl.robbertvdzon.hkh.zoek.eindtest.impl

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.archive.ArchiveSettings
import nl.robbertvdzon.hkh.zoek.cli.QueryTermExtractor
import nl.robbertvdzon.hkh.zoek.eindtest.EindtestLoader
import nl.robbertvdzon.hkh.zoek.eindtest.EindtestQuestion
import nl.robbertvdzon.hkh.zoek.eindtest.QuestionType
import java.nio.file.Files
import java.nio.file.Path

// Leest alle bestanden eindtest-*.tsv uit de bronmateriaalmap. Kolommen (tab-gescheiden): type, vraag, bronnen (;), referentieantwoord, notitie.
// De zoektermen worden niet door de opsteller gekozen maar uit de vraag afgeleid, zoals bij een echte bezoeker.
class TsvEindtestLoader(private val settings: ArchiveSettings, private val terms: QueryTermExtractor) : EindtestLoader {

    override fun load(): List<EindtestQuestion> {
        val directory = listOf(Path.of(settings.directory), Path.of("module-3", "hkh-zoekproeftuin", settings.directory)).first { Files.isDirectory(it) }
        return Files.list(directory).use { files -> files.filter { it.fileName.toString().matches(Regex("eindtest-.*\\.tsv")) }.sorted().toList() }
            .flatMap { file -> Files.readAllLines(file).filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("type\t") }.map { parse(it, file) } }
    }

    private fun parse(line: String, file: Path): EindtestQuestion {
        val c = line.split('\t')
        require(c.size >= 4) { "Verwacht minstens 4 kolommen in ${file.fileName}: $line" }
        val question = c[1].trim()
        return EindtestQuestion(
            type = QuestionType.valueOf(c[0].trim()),
            query = SearchQuery(question, terms.extract(question)),
            requiredSourceIds = c[2].split(';').map { it.trim() }.filter { it.isNotEmpty() },
            referenceAnswer = c[3].trim(),
            note = c.getOrElse(4) { "" }.trim(),
        )
    }
}
