package nl.robbertvdzon.hkh.zoek.testset.impl

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.ArchiveSettings
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.testdata.fictionalDocuments
import nl.robbertvdzon.hkh.zoek.testset.ProefsetEntry
import nl.robbertvdzon.hkh.zoek.testset.ProefsetLoader
import java.nio.file.Files
import java.nio.file.Path

const val FICTIONAL_CATEGORY = "fictieve controle (R1)"

class FileProefsetLoader(private val archive: ArchiveSettings, private val analysis: AnalysisSettings) : ProefsetLoader {

    override fun load(): List<ProefsetEntry> {
        val wanted = locate().let { Files.readAllLines(it) }.filter { it.isNotBlank() }.map { it.split('\t') }.associate { it[0] to it[1] }
        val documents = TsvArchiveLoader(archive.copy(perCollection = Int.MAX_VALUE)).load().associateBy { it.id }
        val missing = wanted.keys - documents.keys
        check(missing.isEmpty()) { "Proefset verwijst naar onbekende documenten: ${missing.take(5)}" }
        return wanted.map { (id, category) -> ProefsetEntry(category, documents.getValue(id)) } +
            fictionalDocuments.map { ProefsetEntry(FICTIONAL_CATEGORY, it) }
    }

    private fun locate(): Path {
        val candidates = listOf(
            Path.of(archive.directory, analysis.testSetFile),
            Path.of("module-3", "hkh-zoekproeftuin", archive.directory, analysis.testSetFile),
        )
        return candidates.firstOrNull { Files.isRegularFile(it) } ?: error("Proefset niet gevonden (draai ProefsetMain). Gezocht in: ${candidates.joinToString()}")
    }
}
