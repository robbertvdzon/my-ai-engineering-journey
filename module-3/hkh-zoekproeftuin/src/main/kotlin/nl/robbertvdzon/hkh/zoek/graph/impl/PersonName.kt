package nl.robbertvdzon.hkh.zoek.graph.impl

import nl.robbertvdzon.hkh.zoek.graph.GraphSettings

// Een persoonsnaam in voornamen en achternaam. Initialen zijn voornamen van één letter.
data class PersonName(
    val given: List<String>,
    // Achternaam met voorvoegsels, bijvoorbeeld "de Ruiter".
    val surname: List<String>,
    val display: String,
) {
    val surnameKey: String get() = surname.joinToString(" ") { simple(it) }
    val givenKeys: List<String> get() = given.map { simple(it) }

    // Minstens één voornaam die geen initiaal is.
    val hasFullGivenName: Boolean get() = givenKeys.any { it.length > 1 }

    companion object {
        fun simple(token: String) = token.lowercase().replace(Regex("[^\\p{L}0-9]"), "")
    }
}

enum class PersonMatch {
    // Dezelfde voornamen en achternaam.
    EXACT,

    // Dezelfde achternaam, voornamen die bij elkaar passen (initiaal, verkorte vorm of ontbrekende tweede voornaam).
    COMPATIBLE,

    // Alleen de achternaam is bekend aan één kant.
    SURNAME_ONLY,
    NONE,
}

class PersonNameParser(private val settings: GraphSettings) {
    private val initial = Regex("^(\\p{Lu}\\.?)+$")
    private val capitalized = Regex("^\\p{Lu}[\\p{L}'.-]*$")

    // Een naam als persoon lezen. Met `allowSurnameOnly` is één woord ook een (achter)naam.
    fun parse(name: String, allowSurnameOnly: Boolean = false): PersonName? {
        var tokens = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        // Functies en titels vóór de naam, ook "koster/boekhandelaar/correspondent".
        tokens = dropTitles(tokens)
        if (tokens.isEmpty() || tokens.size > 7) return null
        if (tokens.any { tok -> tok.any { it.isDigit() || it in "(),;:" } }) return null
        val valid = tokens.all { token -> isParticle(token) || capitalized.matches(token) || initial.matches(token) }
        if (!valid) return null
        if (isParticle(tokens.last())) return null

        var surnameStart = tokens.size - 1
        while (surnameStart > 0 && isParticle(tokens[surnameStart - 1])) surnameStart--
        val given = tokens.subList(0, surnameStart)
        val surname = tokens.subList(surnameStart, tokens.size)
        if (given.isEmpty() && !allowSurnameOnly) return null
        if (given.any { isParticle(it) }) return null
        return PersonName(given, surname, tokens.joinToString(" "))
    }

    fun match(a: PersonName, b: PersonName): PersonMatch {
        if (a.surnameKey != b.surnameKey) return PersonMatch.NONE
        if (a.given.isEmpty() || b.given.isEmpty()) return PersonMatch.SURNAME_ONLY
        if (a.givenKeys == b.givenKeys) return PersonMatch.EXACT
        val n = minOf(a.given.size, b.given.size)
        val fits = (0 until n).all { givenFits(a.givenKeys[it], b.givenKeys[it]) }
        return if (fits) PersonMatch.COMPATIBLE else PersonMatch.NONE
    }

    // Gelijk, een initiaal van de ander of een verkorte vorm van minstens drie letters (Gerard, Gerardus; Nic, Nicolaas).
    private fun givenFits(x: String, y: String): Boolean {
        if (x == y) return true
        val (short, long) = if (x.length <= y.length) x to y else y to x
        if (short.length == 1) return long.startsWith(short)
        return short.length >= 3 && long.startsWith(short)
    }

    private fun isParticle(token: String) = token.lowercase() in settings.particles

    private fun dropTitles(tokens: List<String>): List<String> {
        var rest = tokens
        while (rest.size > 1) {
            val first = rest[0].lowercase()
            val two = rest.take(2).joinToString(" ") { it.lowercase() }
            rest = when {
                two in settings.titles -> rest.drop(2)
                first in settings.titles || first.contains('/') -> rest.drop(1)
                else -> return rest
            }
        }
        return rest
    }
}
