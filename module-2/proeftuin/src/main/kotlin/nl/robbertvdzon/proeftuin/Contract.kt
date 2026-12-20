package nl.robbertvdzon.proeftuin

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.math.BigDecimal

val json: ObjectMapper = ObjectMapper()
    .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
    .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)

val categorieen = listOf("water", "diefstal", "aanrijding", "brand", "overig")

data class Datum(val dag: Int?, val maand: Int?, val jaar: Int?)
data class Extractie(val categorie: String?, val datum: Datum, val objectNaam: String?, val bedrag: BigDecimal?)

class OngeldigeUitvoer(reden: String) : Exception(reden)

/** Controleert vorm en types. Zegt niets over de juistheid van de inhoud. */
fun leesExtractie(inhoud: String): Extractie {
    val wortel = try {
        json.readTree(inhoud)
    } catch (e: JacksonException) {
        throw OngeldigeUitvoer("geen geldige JSON")
    }
    eisVelden(wortel, "antwoord", setOf("categorie", "datum", "object", "bedrag"))
    val categorie = tekst(wortel["categorie"], "categorie")
    if (categorie != null && categorie !in categorieen) throw OngeldigeUitvoer("onbekende categorie '$categorie'")
    val datum = wortel["datum"]
    eisVelden(datum, "datum", setOf("dag", "maand", "jaar"))
    val bedrag = wortel["bedrag"]
    if (!bedrag.isNull && !bedrag.isNumber) throw OngeldigeUitvoer("bedrag is geen getal of null")
    if (bedrag.isNumber && bedrag.decimalValue().signum() < 0) throw OngeldigeUitvoer("bedrag is negatief")
    return Extractie(
        categorie,
        Datum(geheel(datum["dag"], "dag", 1..31), geheel(datum["maand"], "maand", 1..12), geheel(datum["jaar"], "jaar", 1900..2100)),
        tekst(wortel["object"], "object"),
        if (bedrag.isNull) null else bedrag.decimalValue(),
    )
}

private fun eisVelden(node: JsonNode?, naam: String, velden: Set<String>) {
    if (node == null || !node.isObject) throw OngeldigeUitvoer("$naam is geen object")
    val aanwezig = node.fieldNames().asSequence().toSet()
    if (aanwezig != velden) throw OngeldigeUitvoer("$naam heeft velden $aanwezig in plaats van $velden")
}

private fun tekst(node: JsonNode, naam: String): String? = when {
    node.isNull -> null
    node.isTextual -> node.asText()
    else -> throw OngeldigeUitvoer("$naam is geen tekst of null")
}

private fun geheel(node: JsonNode, naam: String, bereik: IntRange): Int? {
    if (node.isNull) return null
    if (!node.isIntegralNumber || !node.canConvertToInt() || node.intValue() !in bereik) {
        throw OngeldigeUitvoer("$naam is geen geheel getal in $bereik of null")
    }
    return node.intValue()
}

/** Applicatiecontrole: een jaartal dat niet letterlijk in de melding staat, is verzonnen of afgeleid. */
fun jaarStaatInMelding(extractie: Extractie, melding: String): Boolean {
    val jaar = extractie.datum.jaar ?: return true
    return Regex("(?<!\\d)$jaar(?!\\d)").containsMatchIn(melding)
}
