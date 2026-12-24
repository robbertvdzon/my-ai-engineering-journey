package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.impl.PostgresAnalysisStore
import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

private data class GoldFact(val documentId: String, val anchor: String, val certainty: String)

// R7p stap 4: recall van de feitextractie op handgemaakte gouden feiten (bronmateriaal/gouden-feiten.tsv), en een steekproef
// van geëxtraheerde feiten voor de handmatige beoordeling van de precision.
// Een gouden feit is gevonden als een geldig feit een bewijs heeft dat de ankertekst bevat. De verwachte zekerheid
// (certain, approximate, uncertain) moet kloppen: een vermoeden dat als vaststaand feit is opgeslagen, telt als fout.
// ZOEK_GOUD_MODUS: COMBINED (standaard) of SEPARATE. ZOEK_GOUD_VARIANTEN: standaard alle vier.
fun main() {
    val settings = loadAnalysisSettings()
    val archive = loadArchiveSettings()
    val mode = AnalysisMode.valueOf(System.getenv("ZOEK_GOUD_MODUS") ?: "COMBINED")
    val gold = readGold(archive.directory, settings.goldFactsFile)
    val goldDocs = gold.map { it.documentId }.distinct()
    val variants = (System.getenv("ZOEK_GOUD_VARIANTEN") ?: settings.variants.joinToString(",") { it.id }).split(',').map { settings.variant(it.trim()) }
    println("${gold.size} gouden feiten in ${goldDocs.size} artikelen; modus $mode.\n")

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val store = PostgresAnalysisStore(database, settings.schema)
        println("| Model | Artikelen met analyse | Gouden feiten gevonden | Recall | Zekerheid juist | Geldige feiten per artikel | Afgekeurd per artikel |")
        println("|---|---:|---:|---:|---:|---:|---:|")
        val sample = StringBuilder()
        variants.forEach { variant ->
            val outcomes = store.loadAll(variant.provider, variant.model, settings.promptVersion, mode).filterKeys { it in goldDocs }
            var found = 0
            var certaintyRight = 0
            var considered = 0
            gold.forEach { g ->
                val outcome = outcomes[g.documentId] ?: return@forEach
                considered++
                val matches = outcome.analysis!!.facts.filter { normalize(g.anchor) in normalize(it.evidence) }
                if (matches.isNotEmpty()) {
                    found++
                    // Bij zekere gouden feiten mag elke waarde; bij onzekere moet minstens één passend feit de onzekerheid bewaren.
                    if (g.certainty == "certain" || matches.any { it.certainty != "certain" }) certaintyRight++
                }
            }
            val facts = outcomes.values.sumOf { it.analysis!!.facts.size }
            val rejected = outcomes.values.sumOf { it.rejectedFacts.size }
            println(
                "| ${variant.id} ${variant.model.substringAfterLast('/')} | ${outcomes.size}/${goldDocs.size} | $found/$considered | ${pct(found, considered)} | $certaintyRight/$found | " +
                    "${String.format(DUTCH, "%.1f", facts.toDouble() / outcomes.size.coerceAtLeast(1))} | ${String.format(DUTCH, "%.1f", rejected.toDouble() / outcomes.size.coerceAtLeast(1))} |",
            )
            sample.append("\n--- ${variant.id} ${variant.model} ---\n")
            outcomes.values.sortedBy { it.documentId }.forEach { outcome ->
                sample.append("[${outcome.documentId}]\n")
                outcome.analysis!!.facts.forEach { sample.append("  ${it.subject} | ${it.relation} | ${it.objectValue} | ${it.year ?: "-"} | ${it.certainty} | \"${it.evidence.take(100)}\"\n") }
            }
        }
        if (System.getenv("ZOEK_GOUD_TOON") == "ja") println("\nGeëxtraheerde feiten voor de handmatige beoordeling:$sample")
    }
}

private fun readGold(directory: String, file: String): List<GoldFact> {
    val path = listOf(Path.of(directory, file), Path.of("module-3", "hkh-zoekproeftuin", directory, file)).first { Files.isRegularFile(it) }
    return Files.readAllLines(path).filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
        val columns = line.split('\t')
        GoldFact(columns[0], columns[1], columns[2])
    }
}

private fun normalize(text: String) = text.replace(Regex("\\s+"), " ").trim().lowercase()
private fun pct(part: Int, total: Int) = if (total == 0) "–" else String.format(DUTCH, "%.0f%%", part * 100.0 / total)
