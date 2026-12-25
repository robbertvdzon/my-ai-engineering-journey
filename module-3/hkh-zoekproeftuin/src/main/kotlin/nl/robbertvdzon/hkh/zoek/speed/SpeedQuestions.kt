package nl.robbertvdzon.hkh.zoek.speed

import nl.robbertvdzon.hkh.zoek.analysis.loadAnalysisSettings
import nl.robbertvdzon.hkh.zoek.archive.impl.TsvReferenceQuestionLoader
import nl.robbertvdzon.hkh.zoek.archive.loadArchiveSettings
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.graph.loadGraphSettings
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName

// Alle vragen met gouden bronnen uit R5p–R8p, beperkt tot vragen waarvan alle bronnen in het schema staan
// (de vier fictieve controleartikelen uit R1 zitten niet in het echte archief).
data class SpeedQuestions(val questions: List<ReferenceQuestion>, val skipped: Int)

fun loadSpeedQuestions(database: Database, schema: String): SpeedQuestions {
    val archive = loadArchiveSettings()
    val analysis = loadAnalysisSettings()
    val graph = loadGraphSettings()
    val files = listOf(archive.referenceQuestionsFile, analysis.exactQuestionsFile, analysis.broadQuestionsFile, graph.questionsFile).distinct()
    val all = files.flatMap { TsvReferenceQuestionLoader(archive.copy(referenceQuestionsFile = it)).load() }.distinctBy { it.query.vraag }
    val existing = database.withConnection { c ->
        c.createStatement().use { s -> s.executeQuery("SELECT id FROM ${requireSafeName(schema)}.documents").use { r -> buildSet { while (r.next()) add(r.getString(1)) } } }
    }
    val usable = all.filter { it.requiredSourceIds.isNotEmpty() && it.requiredSourceIds.all { id -> id in existing } }
    return SpeedQuestions(usable, all.size - usable.size)
}
