package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.testset.impl.MixedTestSetSelector
import java.nio.file.Files
import java.nio.file.Path

// Kiest de proefset van R7p uit het hele archief en schrijft de document-ID's naar bronmateriaal/proefset.txt (lokaal, niet in git).
fun main() {
    val archive = loadArchiveSettings().let { it.copy(perCollection = Int.MAX_VALUE) }
    val all = TsvArchiveLoader(archive).load()
    val testSet = MixedTestSetSelector().select(all)
    testSet.categories.forEach { (name, documents) ->
        val words = documents.map { it.tekst.split(Regex("\\s+")).size }
        println("$name: ${documents.size} documenten, woorden min ${words.minOrNull()} / mediaan ${words.sorted().getOrNull(words.size / 2)} / max ${words.maxOrNull()}")
    }
    check(testSet.documents.size == testSet.documents.map { it.id }.toSet().size) { "Een document staat dubbel in de proefset" }
    val file = Path.of(archive.directory, "proefset.txt").let { if (Files.isDirectory(it.parent)) it else Path.of("module-3", "hkh-zoekproeftuin").resolve(it) }
    Files.writeString(file, testSet.categories.flatMap { (name, docs) -> docs.map { "${it.id}\t$name" } }.joinToString("\n") + "\n")
    println("\n${testSet.documents.size} documenten; ID's staan in $file")
}
