package nl.robbertvdzon.hkh.zoek.archive.impl

import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.archive.ArchiveSettings
import nl.robbertvdzon.hkh.zoek.archive.ReferenceQuestionLoader
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion
import java.nio.file.Files
import java.nio.file.Path

// Formaat per regel (tab-gescheiden): vraag, zoektermen (met ; ertussen), vereiste bronnen (met ; ertussen).
// Regels die met # beginnen en lege regels worden overgeslagen. Het bestand is UTF-8.
class TsvReferenceQuestionLoader(private val settings: ArchiveSettings) : ReferenceQuestionLoader {

    override fun load(): List<ReferenceQuestion> {
        val file = locate()
        return Files.readAllLines(file).filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val columns = line.split('\t')
            require(columns.size == 3) { "Verwacht 3 kolommen (vraag, zoektermen, bronnen) in: $line" }
            ReferenceQuestion(
                query = SearchQuery(vraag = columns[0].trim(), zoektermen = split(columns[1])),
                requiredSourceIds = split(columns[2]),
            )
        }
    }

    private fun split(value: String) = value.split(';').map { it.trim() }.filter { it.isNotEmpty() }

    private fun locate(): Path {
        val candidates = listOf(
            Path.of(settings.directory, settings.referenceQuestionsFile),
            Path.of("module-3", "hkh-zoekproeftuin", settings.directory, settings.referenceQuestionsFile),
        )
        return candidates.firstOrNull { Files.isRegularFile(it) }
            ?: error("Referentievragen niet gevonden. Gezocht in: ${candidates.joinToString()}")
    }
}
