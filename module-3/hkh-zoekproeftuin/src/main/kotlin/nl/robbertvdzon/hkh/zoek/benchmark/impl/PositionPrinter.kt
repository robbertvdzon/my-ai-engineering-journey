package nl.robbertvdzon.hkh.zoek.benchmark.impl

import nl.robbertvdzon.hkh.zoek.benchmark.QuestionReport

// Laat per vraag zien op welke positie elke vereiste bron staat, per zoekmachine. Zo zie je wat reranking verschuift.
class PositionPrinter {

    fun format(reportsPerEngine: Map<String, List<QuestionReport>>): String {
        val first = reportsPerEngine.values.first()
        return first.indices.filter { first[it].question.requiredSourceIds.isNotEmpty() }.joinToString("\n\n") { index ->
            val question = first[index].question
            val lines = reportsPerEngine.map { (engine, reports) ->
                val results = reports[index].results
                val positions = question.requiredSourceIds.joinToString(", ") { id ->
                    val position = results.indexOfFirst { it.document.id == id } + 1
                    "$id " + if (position == 0) "–" else "#$position"
                }
                "  ${engine.padEnd(ENGINE_WIDTH)} $positions"
            }
            (listOf("Vraag: ${question.query.vraag}") + lines).joinToString("\n")
        }
    }

    private companion object {
        const val ENGINE_WIDTH = 44
    }
}
