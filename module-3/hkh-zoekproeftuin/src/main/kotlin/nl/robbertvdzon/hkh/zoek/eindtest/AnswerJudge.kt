package nl.robbertvdzon.hkh.zoek.eindtest

import nl.robbertvdzon.hkh.zoek.llm.LlmResponse

// Beoordeling van een antwoord tegen het referentieantwoord: 0 = fout/ontbreekt, 1 = deels, 2 = juist/volledig.
data class JudgeVerdict(val correctness: Int, val completeness: Int, val explanation: String, val usage: LlmResponse?)

interface AnswerJudge {
    fun judge(question: String, referenceAnswer: String, answer: String): JudgeVerdict
}
