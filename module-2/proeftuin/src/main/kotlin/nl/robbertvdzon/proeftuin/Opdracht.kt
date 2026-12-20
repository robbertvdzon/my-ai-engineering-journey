package nl.robbertvdzon.proeftuin

import java.math.BigDecimal

val systeemprompt = """
    Je haalt gegevens uit een Nederlandse schademelding. Geef uitsluitend JSON, zonder uitleg of codeblok:
    {"categorie": ..., "datum": {"dag": ..., "maand": ..., "jaar": ...}, "object": ..., "bedrag": ...}

    - categorie: water, diefstal, aanrijding, brand of overig. Gebruik null als er onvoldoende informatie is.
    - datum: de datum van het schadevoorval. dag, maand en jaar zijn gehele getallen.
      Gebruik voor jaar alleen een jaartal dat bij het schadevoorval hoort en in de melding staat. Anders null.
    - object: het beschadigde voorwerp als tekst, zonder lidwoord of 'mijn'. Anders null.
    - bedrag: het geldende schadebedrag in euro's als getal. Bij een expliciete correctie geldt het
      gecorrigeerde bedrag. Is er geen bedrag, dan null.

    Voorbeeld
    Melding: Op 3 maart reed iemand tegen mijn geparkeerde fiets, die ik in 2021 kocht. De schatting was 120 euro, maar dat moet 95 euro zijn.
    Antwoord: {"categorie": "aanrijding", "datum": {"dag": 3, "maand": 3, "jaar": null}, "object": "fiets", "bedrag": 95}
""".trimIndent()

private fun nullbaar(type: String) = mapOf("type" to listOf(type, "null"))
private fun strikt(velden: Map<String, Any>) = mapOf(
    "type" to "object",
    "properties" to velden,
    "required" to velden.keys.toList(),
    "additionalProperties" to false,
)

val antwoordSchema = strikt(
    linkedMapOf(
        "categorie" to mapOf("type" to listOf("string", "null"), "enum" to categorieen + null),
        "datum" to strikt(linkedMapOf("dag" to nullbaar("integer"), "maand" to nullbaar("integer"), "jaar" to nullbaar("integer"))),
        "object" to nullbaar("string"),
        "bedrag" to nullbaar("number"),
    )
)

data class Testmelding(val naam: String, val tekst: String, val verwacht: Extractie)

private fun verwacht(jaar: Int?, bedrag: String?) =
    Extractie("water", Datum(8, 5, jaar), "parket", bedrag?.let { BigDecimal(it) })

val testmeldingen = listOf(
    Testmelding(
        "lekkage",
        "Op 8 mei is door een lekkage mijn parket beschadigd. Ik heb nog geen offerte.",
        verwacht(null, null),
    ),
    Testmelding(
        "correctie",
        "Mijn parket uit 2019 is op 8 mei 2026 beschadigd door een lekkage. De offerte is €900. Correctie: de geldige offerte is €750.",
        verwacht(2026, "750"),
    ),
    Testmelding(
        "oud parket",
        "Mijn parket uit 2019 is op 8 mei door een lekkage beschadigd.",
        verwacht(null, null),
    ),
)

/** Inhoudelijke beoordeling: welke velden wijken af van de verwachting? */
fun afwijkingen(gekregen: Extractie, verwacht: Extractie): List<String> = buildList {
    if (gekregen.categorie != verwacht.categorie) add("categorie=${gekregen.categorie}")
    if (gekregen.datum != verwacht.datum) add("datum=${gekregen.datum}")
    if (!gekregen.objectNaam?.trim().equals(verwacht.objectNaam, ignoreCase = true)) add("object=${gekregen.objectNaam}")
    val zelfde = gekregen.bedrag == null && verwacht.bedrag == null ||
        gekregen.bedrag != null && verwacht.bedrag != null && gekregen.bedrag.compareTo(verwacht.bedrag) == 0
    if (!zelfde) add("bedrag=${gekregen.bedrag}")
}
