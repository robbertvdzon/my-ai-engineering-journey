package nl.robbertvdzon.hkh.zoek

import nl.robbertvdzon.hkh.zoek.benchmark.Benchmark
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion
import nl.robbertvdzon.hkh.zoek.benchmark.impl.BenchmarkService
import nl.robbertvdzon.hkh.zoek.database.impl.PostgresDatabase
import nl.robbertvdzon.hkh.zoek.database.loadDatabaseSettings
import nl.robbertvdzon.hkh.zoek.experiment.Experiment
import nl.robbertvdzon.hkh.zoek.experiment.impl.ExperimentPrinter
import nl.robbertvdzon.hkh.zoek.impl.KeywordSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresSearchEngine
import nl.robbertvdzon.hkh.zoek.impl.PostgresTrigramSearchEngine
import nl.robbertvdzon.hkh.zoek.index.SearchIndexSettings
import nl.robbertvdzon.hkh.zoek.index.impl.PostgresSearchIndexer
import nl.robbertvdzon.hkh.zoek.testdata.extendedDocuments
import nl.robbertvdzon.hkh.zoek.text.impl.HyphenationJoiner
import nl.robbertvdzon.hkh.zoek.text.impl.NoNormalization

private fun question(text: String, term: String, required: List<String>) =
    ReferenceQuestion(SearchQuery(text, listOf(term)), required)

// De grensgevallen van R2p, op F1–F8. Eerst de database starten met start-database.sh.
//   mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.ExperimentMainKt
fun main() {
    PostgresDatabase(loadDatabaseSettings()).use { database ->
        // Drie indexen op dezelfde documenten. Elk verschilt in één onderdeel van "dutch".
        val indexer = PostgresSearchIndexer(database)
        indexer.build(SearchIndexSettings("exp_dutch", "dutch", NoNormalization()), extendedDocuments)
        indexer.build(SearchIndexSettings("exp_simple", "simple", NoNormalization()), extendedDocuments)
        indexer.build(SearchIndexSettings("exp_dutch_join", "dutch", HyphenationJoiner()), extendedDocuments)

        val keyword = KeywordSearchEngine(extendedDocuments)
        val dutch = PostgresSearchEngine(database, "exp_dutch", "dutch", "PG dutch (basis)")
        val simple = PostgresSearchEngine(database, "exp_simple", "simple", "PG simple (zonder stemming)")
        val dutchJoined = PostgresSearchEngine(database, "exp_dutch_join", "dutch", "PG dutch + afbreking samengevoegd")
        val trigram = PostgresTrigramSearchEngine(database, "exp_dutch", 0.6, "PG pg_trgm (drempel 0,6)")

        val experiments = listOf(
            // Wat verandert: de taalconfiguratie, en bij de laatste variant de bewerking van de zoektekst.
            Experiment(
                "1 + 3 · Stemming en afgebroken woorden",
                "variant 2: taalconfiguratie dutch → simple; variant 3: zoektekst met samengevoegde afbreking",
                question("Waar komt bakkerij voor?", "bakkerij", listOf("F1", "F2", "F4", "F7", "F8")),
                listOf(keyword, dutch, simple, dutchJoined),
            ),
            // Wat verandert: alleen de zoekmethode, de term is hetzelfde.
            Experiment(
                "2a · Huisnummer 12",
                "zoekmethode: heel woord, full-text, fuzzy",
                question("Welke bronnen noemen huisnummer 12?", "12", listOf("F1", "F2", "F5")),
                listOf(keyword, dutch, trigram),
            ),
            Experiment(
                "2b · Huisnummer 12A",
                "zoekmethode: heel woord, full-text, fuzzy",
                question("Welke bronnen noemen huisnummer 12A?", "12a", listOf("F3", "F6")),
                listOf(keyword, dutch, trigram),
            ),
            Experiment(
                "4 · Naamvariant Oostrum / Oostrom",
                "zoekmethode: heel woord, full-text, fuzzy",
                question("Welke bronnen noemen de heer Oostrum (of Oostrom)?", "oostrum", listOf("F5", "F6")),
                listOf(keyword, dutch, trigram),
            ),
        )

        val benchmark: Benchmark = BenchmarkService()
        val printer = ExperimentPrinter()
        experiments.forEach { experiment ->
            val rows = experiment.engines.map { engine ->
                engine.name to benchmark.run(engine, listOf(experiment.question)).single()
            }
            println(
                printer.format(
                    experiment.title, experiment.changes, experiment.question.query.vraag,
                    experiment.question.requiredSourceIds, rows,
                ),
            )
            println()
        }
    }
}
