package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.impl.PostgresAnalysisStore
import nl.robbertvdzon.hkh.zoek.analysis.impl.RegressionAnalysisCostEstimator
import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// R7p stap 7: schat wat het kost om alle records te analyseren, op basis van de gemeten analyses van de proefset.
// De proefset bevat relatief lange artikelen, dus het gemiddelde per artikel past niet op het hele archief (mediaan 32 woorden).
// Daarom per modelvariant een rechte lijn tegen het aantal woorden (zie RegressionAnalysisCostEstimator).
fun main() {
    val settings = loadAnalysisSettings()
    val mode = AnalysisMode.valueOf(System.getenv("ZOEK_KOSTEN_MODUS") ?: "COMBINED")
    val all = TsvArchiveLoader(loadArchiveSettings().copy(perCollection = Int.MAX_VALUE)).load()
    val allWords = all.map { it.tekst.split(Regex("\\s+")).size.toDouble() }
    println("Hele archief: ${all.size} records, mediaan ${allWords.sorted()[allWords.size / 2].toInt()} woorden, gemiddeld ${String.format(DUTCH, "%.0f", allWords.average())} woorden.\n")

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val estimates = RegressionAnalysisCostEstimator(PostgresAnalysisStore(database, settings.schema), settings).estimate(all, mode)
        println("| Model | Gemeten artikelen | Gemiddeld woorden | Kosten/1.000 (gemeten) | Kosten alle records (lijn) | Tijd alle records (lijn, sequentieel) | Tokens in/uit alle records |")
        println("|---|---:|---:|---:|---:|---:|---:|")
        estimates.forEach { e ->
            println(
                "| ${e.variantId} ${e.model.substringAfterLast('/')} | ${e.measuredDocuments} | ${String.format(DUTCH, "%.0f", e.averageWordsMeasured)} | " +
                    "${e.measuredCostPer1000?.let { "$" + String.format(Locale.US, "%.3f", it) } ?: "lokaal"} | " +
                    "${e.totalCostUsd?.let { "$" + String.format(Locale.US, "%.2f", it) } ?: "$0 (lokaal)"} | " +
                    "${e.totalHours?.let { String.format(DUTCH, "%.1f uur", it) } ?: "?"} | " +
                    "${e.totalInputTokens?.let { String.format(DUTCH, "%.1f", it / 1_000_000) }} M / ${e.totalOutputTokens?.let { String.format(DUTCH, "%.1f", it / 1_000_000) }} M |",
            )
        }
    }
}
