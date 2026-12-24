package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisOutcome
import nl.robbertvdzon.hkh.zoek.analysis.impl.PostgresAnalysisStore
import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvArchiveLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

// R7p stap 7: schat wat het kost om alle records te analyseren, op basis van de gemeten analyses van de proefset.
// De proefset bevat relatief lange artikelen, dus het gemiddelde per artikel past niet op het hele archief (mediaan 32 woorden).
// Daarom: per modelvariant een rechte lijn (kleinste kwadraten) door kosten, tijd en tokens tegen het aantal woorden van het
// artikel, toegepast op de woordaantallen van alle records. De gemeten gemiddelden staan ernaast.
fun main() {
    val settings = loadAnalysisSettings()
    val mode = AnalysisMode.valueOf(System.getenv("ZOEK_KOSTEN_MODUS") ?: "COMBINED")
    val all = TsvArchiveLoader(loadArchiveSettings().copy(perCollection = Int.MAX_VALUE)).load()
    val wordsById = all.associate { it.id to words(it) }
    val allWords = all.map { words(it).toDouble() }
    println("Hele archief: ${all.size} records, mediaan ${allWords.sorted()[allWords.size / 2].toInt()} woorden, gemiddeld ${String.format(DUTCH, "%.0f", allWords.average())} woorden.\n")

    PostgresDatabase(loadDatabaseSettings()).use { database ->
        val store = PostgresAnalysisStore(database, settings.schema)
        println("| Model | Gemeten artikelen | Gemiddeld woorden | Kosten/1.000 (gemeten) | Kosten alle records (lijn) | Tijd alle records (lijn, sequentieel) | Tokens in/uit alle records |")
        println("|---|---:|---:|---:|---:|---:|---:|")
        settings.variants.forEach { variant ->
            val outcomes = store.loadAll(variant.provider, variant.model, settings.promptVersion, mode).values.filter { it.usable }
            val points = outcomes.filter { it.documentId in wordsById }
            if (points.size < 10) return@forEach
            val x = points.map { wordsById.getValue(it.documentId).toDouble() }
            fun line(selector: (AnalysisOutcome) -> Double?): Pair<Double, Double>? {
                val y = points.map { selector(it) ?: return null }
                return fit(x, y)
            }
            fun total(model: Pair<Double, Double>?) = model?.let { (a, b) -> all.sumOf { maxOf(0.0, a + b * wordsById.getValue(it.id)) } }
            val cost = total(line { it.usage.costUsd })
            val millis = total(line { it.usage.durationMs })
            val tokensIn = total(line { it.usage.inputTokens.toDouble() })
            val tokensOut = total(line { it.usage.outputTokens.toDouble() })
            val measuredCost = points.mapNotNull { it.usage.costUsd }.average() * 1000
            println(
                "| ${variant.id} ${variant.model.substringAfterLast('/')} | ${points.size} | ${String.format(DUTCH, "%.0f", x.average())} | " +
                    "${if (variant.provider == "ollama") "lokaal" else "$" + String.format(Locale.US, "%.3f", measuredCost)} | " +
                    "${if (variant.provider == "ollama") "$0 (lokaal)" else cost?.let { "$" + String.format(Locale.US, "%.2f", it) } ?: "?"} | " +
                    "${millis?.let { String.format(DUTCH, "%.1f uur", it / 3_600_000) } ?: "?"} | " +
                    "${tokensIn?.let { String.format(DUTCH, "%.1f", it / 1_000_000) }} M / ${tokensOut?.let { String.format(DUTCH, "%.1f", it / 1_000_000) }} M |",
            )
        }
    }
}

private fun words(document: Document) = document.tekst.split(Regex("\\s+")).size

// y = a + b·x, kleinste kwadraten.
private fun fit(x: List<Double>, y: List<Double>): Pair<Double, Double> {
    val mx = x.average()
    val my = y.average()
    val sxx = x.sumOf { (it - mx) * (it - mx) }
    val b = if (sxx == 0.0) 0.0 else x.indices.sumOf { (x[it] - mx) * (y[it] - my) } / sxx
    return (my - b * mx) to b
}
