package nl.robbertvdzon.proeftuin

import java.io.File
import java.time.LocalDate

private val proefdossiers = listOf("EN03", "EW02", "EO01")

/** Draait de proefmeldingen en de polisvragen tegen de server die nu aanstaat. */
fun b7(label: String) {
    val client = MlxClient()
    val regels = mutableListOf<Map<String, Any?>>()

    val set = leesSet("b6-eind").associateBy { it.id }
    for (id in proefdossiers) {
        val inhoud = client.chat(systeemprompt, set.getValue(id).tekst)
        val contract = runCatching { leesExtractie(inhoud) }.fold({ "geldig" }, { "ongeldig: ${it.message}" })
        regels += mapOf("proef" to "extractie", "id" to id, "uitvoer" to inhoud, "contract" to contract)
    }

    val bronnen = polissen()
    for (datum in listOf("2026-06-30", "2026-07-01").map(LocalDate::parse)) {
        val vraag = "Wat is het eigen risico bij lekkage op $datum?"
        val juist = bronnen.single { it.geldtVoor("water", datum) }
        fun vraagModel(conditie: String, passage: Polis?) {
            val invoer = if (passage == null) vraag else "Bron: ${passage.passage()}\n\nVraag: $vraag"
            val inhoud = client.chat(polisprompt, invoer)
            val antwoord = leesPolisAntwoord(inhoud)
            regels += mapOf(
                "proef" to "polis", "datum" to "$datum", "conditie" to conditie, "uitvoer" to inhoud,
                "bedrag" to antwoord?.bedrag, "broncode" to antwoord?.broncode,
                "oordeel" to oordeel(antwoord, juist.eigenRisico, passage),
            )
        }
        vraagModel("zonder bron", null)
        vraagModel("met bron", juist)
    }
    // W2 uit de bronset: de code vindt dan geen geldige passage en vraagt het model niets.
    val datum = LocalDate.parse("2026-07-01")
    val zonderW2 = bronnen.filter { it.code != "W2" }.filter { it.geldtVoor("water", datum) }
    regels += mapOf(
        "proef" to "polis", "datum" to "$datum", "conditie" to "W2 verwijderd",
        "oordeel" to if (zonderW2.isEmpty()) "bewijs ontbreekt" else "onverwacht: ${zonderW2.map { it.code }}",
    )

    val map = File("module-2").takeIf { it.isDirectory }?.resolve("adapter/resultaten") ?: File("../adapter/resultaten")
    val tekst = regels.joinToString("") { json.writeValueAsString(it) + "\n" }
    map.apply { mkdirs() }.resolve("b7-$label.jsonl").writeText(tekst)
    print(tekst)
}
