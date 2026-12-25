package nl.robbertvdzon.hkh.zoek.eindtest.impl

import com.fasterxml.jackson.databind.ObjectMapper
import nl.robbertvdzon.hkh.zoek.eindtest.AnswerJudge
import nl.robbertvdzon.hkh.zoek.eindtest.JudgeVerdict
import nl.robbertvdzon.hkh.zoek.llm.LlmClient

// Een ander (en sterk) model dan de modellen die antwoorden, zodat een model zijn eigen stijl niet beloont.
// De beoordelaar ziet alleen vraag, referentieantwoord en antwoord, niet de bronnen: het gaat om overeenstemming met het referentieantwoord.
class LlmAnswerJudge(private val llm: LlmClient) : AnswerJudge {
    private val mapper = ObjectMapper()

    private val system = """
        Je beoordeelt een antwoord op een vraag over de geschiedenis van Heemskerk, door het te vergelijken met een referentieantwoord dat uit de bronnen is afgeleid.
        - juistheid: 2 = alle genoemde feiten komen overeen met het referentieantwoord; 1 = het hoofdfeit klopt maar een detail wijkt af of is onduidelijk; 0 = het hoofdfeit is fout, ontbreekt of is verzonnen.
        - volledigheid: 2 = alle belangrijke punten uit het referentieantwoord staan erin; 1 = een deel; 0 = vrijwel niets.
        Een antwoord dat zegt dat het archief het niet weet, is bij een vraag met een inhoudelijk referentieantwoord juistheid 0 en volledigheid 0.
        Antwoord met uitsluitend een JSON-object: {"juistheid": 0|1|2, "volledigheid": 0|1|2, "toelichting": "een zin"}
    """.trimIndent()

    override fun judge(question: String, referenceAnswer: String, answer: String): JudgeVerdict {
        val response = llm.complete(system, "Vraag: $question\n\nReferentieantwoord: $referenceAnswer\n\nTe beoordelen antwoord: $answer")
        val json = response.text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val node = runCatching { mapper.readTree(json) }.getOrNull()
            ?: return JudgeVerdict(0, 0, "Beoordelaar gaf geen geldige JSON: ${response.text.take(80)}", response)
        return JudgeVerdict(node.path("juistheid").asInt(0).coerceIn(0, 2), node.path("volledigheid").asInt(0).coerceIn(0, 2), node.path("toelichting").asText(), response)
    }
}
