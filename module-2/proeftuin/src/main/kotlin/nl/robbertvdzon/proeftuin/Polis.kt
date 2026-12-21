package nl.robbertvdzon.proeftuin

import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

data class Polis(val code: String, val categorie: String, val vanaf: LocalDate?, val totEnMet: LocalDate?, val eigenRisico: BigDecimal) {
    fun geldtVoor(gevraagd: String, datum: LocalDate) =
        categorie == gevraagd && (vanaf == null || datum >= vanaf) && (totEnMet == null || datum <= totEnMet)

    fun passage() = "[$code] Categorie $categorie. " + (vanaf?.let { "Geldig vanaf $it. " } ?: "") +
        (totEnMet?.let { "Geldig tot en met $it. " } ?: "") + "Eigen risico: $eigenRisico euro."
}

fun leesPolissen(regels: List<String>) = regels.filter { it.isNotBlank() }.map { regel ->
    val (code, categorie, vanaf, totEnMet, bedrag) = regel.split("|")
    fun datum(s: String) = s.takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
    Polis(code, categorie, datum(vanaf), datum(totEnMet), BigDecimal(bedrag))
}

fun polissen(): List<Polis> = leesPolissen(
    File("module-2/proeftuin/testsets/polissen.txt").takeIf { it.exists() }?.readLines() ?: File("testsets/polissen.txt").readLines()
)

val polisprompt = """
    Je beantwoordt vragen over het eigen risico van een verzekering. Geef uitsluitend JSON, zonder uitleg:
    {"bedrag": ..., "broncode": ...}
    bedrag is een getal in euro's. broncode is de code van de bron waarop het bedrag steunt.
    Gebruik null als je het niet weet of geen bron hebt.
""".trimIndent()

data class PolisAntwoord(val bedrag: BigDecimal?, val broncode: String?)

fun leesPolisAntwoord(inhoud: String): PolisAntwoord? = runCatching {
    val node = json.readTree(inhoud)
    require(node.isObject && node.has("bedrag") && node.has("broncode"))
    val bedrag = node["bedrag"]
    require(bedrag.isNull || bedrag.isNumber)
    PolisAntwoord(
        if (bedrag.isNull) null else bedrag.decimalValue(),
        node["broncode"].let { if (it.isNull) null else it.asText().trim('[', ']') },
    )
}.getOrNull()

/** [meegegeven] is de passage die het model kreeg; zonder passage kan niets onderbouwd zijn. */
fun oordeel(antwoord: PolisAntwoord?, juist: BigDecimal, meegegeven: Polis?): String = when {
    antwoord == null -> "ongeldige uitvoer"
    antwoord.bedrag == null -> "geen bedrag"
    antwoord.bedrag.compareTo(juist) != 0 -> "fout bedrag"
    meegegeven != null && antwoord.broncode == meegegeven.code -> "juist en onderbouwd"
    else -> "juist maar niet onderbouwd"
}
