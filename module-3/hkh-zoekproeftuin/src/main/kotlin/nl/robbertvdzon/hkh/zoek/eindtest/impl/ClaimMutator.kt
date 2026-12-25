package nl.robbertvdzon.hkh.zoek.eindtest.impl

import nl.robbertvdzon.hkh.zoek.eindtest.TestClaim

// Maakt van juiste beweringen (zinnen uit de referentieantwoorden) bewust foute versies, volledig deterministisch:
//  - JAAR: een jaartal in de zin wordt een ander jaartal (verschil 3 tot 34 jaar, de ene keer eerder, de andere keer later);
//  - NAAM: een eigennaam in de zin wordt vervangen door een eigennaam uit een andere vraag.
// Zo is bekend welke waarde fout is en welke juist was, en kost het maken van foute beweringen niets.
class ClaimMutator(private val ignoredNames: Set<String>) {
    private val year = Regex("\\b(1[0-9]{3}|20[0-9]{2})\\b")

    // De zinnen met een jaartal of eigennaam uit een referentieantwoord.
    fun sentences(answer: String): List<String> = answer.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.length in 25..300 && year.containsMatchIn(it) }

    fun keyValues(sentence: String): List<String> = year.findAll(sentence).map { it.value }.toList()

    fun mutateYear(sentence: String, seed: Int): Pair<String, String>? {
        val match = year.find(sentence) ?: return null
        val delta = 3 + (seed * 7) % 32
        val changed = match.value.toInt().let { if (seed % 2 == 0) it + delta else it - delta }
        if (changed > 2026) return null
        return sentence.replaceRange(match.range, changed.toString()) to "JAAR ${match.value}→$changed"
    }

    fun mutateName(sentence: String, replacementPool: List<String>, seed: Int): Pair<String, String>? {
        val words = Regex("\\p{Lu}[\\p{L}'-]{3,}").findAll(sentence).filter { it.range.first > 0 && it.value.lowercase() !in ignoredNames }.toList()
        val target = words.firstOrNull() ?: return null
        val candidates = replacementPool.filter { it != target.value && it.lowercase() !in ignoredNames && !sentence.contains(it) }
        if (candidates.isEmpty()) return null
        val replacement = candidates[(seed * 31) % candidates.size]
        return sentence.replaceRange(target.range, replacement) to "NAAM ${target.value}→$replacement"
    }

    fun correct(sentence: String, questionId: Int, sources: List<String>) = TestClaim(sentence, questionId, sources, true, keyValues(sentence), "geen")
}
