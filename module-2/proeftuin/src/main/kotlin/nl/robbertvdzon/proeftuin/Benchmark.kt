package nl.robbertvdzon.proeftuin

import java.io.File
import java.io.IOException
import java.math.BigDecimal
import kotlin.math.ceil

data class Dossier(val id: String, val tekst: String, val verwacht: Extractie, val objectVarianten: List<String>) {
    val soort get() = when (id.removePrefix("E").first()) {
        'G' -> "gewoon"
        'C' -> "correctie"
        'D' -> "datum"
        else -> "onduidelijk"
    }
}

/** Regelformaat: id|categorie|dag.maand.jaar|object|bedrag|melding, met - voor null. */
fun leesDossier(regel: String): Dossier {
    val (id, categorie, datum, objectNaam, bedrag) = regel.split("|", limit = 6)
    val tekst = regel.split("|", limit = 6)[5].replace(" || ", "\n\n")
    val delen = datum.split(".").map { it.toIntOrNull() }
    val varianten = if (objectNaam == "-") emptyList() else objectNaam.split("/")
    val verwacht = Extractie(
        categorie.takeIf { it != "-" },
        Datum(delen[0], delen[1], delen[2]),
        varianten.firstOrNull(),
        bedrag.takeIf { it != "-" }?.let { BigDecimal(it) },
    )
    return Dossier(id, tekst, verwacht, varianten)
}

fun leesSet(naam: String): List<Dossier> = File(map(), "testsets/$naam.txt").readLines().filter { it.isNotBlank() }.map(::leesDossier)

/** De module-map, zowel bij starten vanaf de root als vanuit de module. */
private fun map() = File("module-2/proeftuin").takeIf { it.isDirectory } ?: File(".")

private val voorvoegsel = Regex("^(de|het|een|mijn|onze|ons)\\s+")
private fun kaal(objectNaam: String?) = objectNaam?.trim()?.lowercase()?.replace(voorvoegsel, "")

/** Namen van de velden die afwijken. */
fun foutieveVelden(gekregen: Extractie, dossier: Dossier): Set<String> = buildSet {
    val verwacht = dossier.verwacht
    if (gekregen.categorie != verwacht.categorie) add("categorie")
    if (gekregen.datum != verwacht.datum) add("datum")
    val objectGoed = if (dossier.objectVarianten.isEmpty()) gekregen.objectNaam == null
    else kaal(gekregen.objectNaam) in dossier.objectVarianten
    if (!objectGoed) add("object")
    val a = gekregen.bedrag
    val b = verwacht.bedrag
    if (!(a == null && b == null || a != null && b != null && a.compareTo(b) == 0)) add("bedrag")
}

data class Uitslag(
    val id: String,
    val soort: String,
    val geldig: Boolean,
    val fouten: Set<String>,
    /** Een jaartal dat er niet hoort te zijn, of een ander jaartal dan verwacht. */
    val foutJaar: Boolean,
    val ms: Double,
    val uitvoer: String,
) {
    val juist get() = geldig && fouten.isEmpty()
}

fun beoordeel(dossier: Dossier, antwoord: Antwoord?, fout: String?, ms: Double): Uitslag {
    val extractie = antwoord?.let { runCatching { valideer(it) }.getOrNull() }
    return Uitslag(
        dossier.id, dossier.soort, extractie != null,
        extractie?.let { foutieveVelden(it, dossier) } ?: emptySet(),
        extractie?.datum?.jaar != null && extractie.datum.jaar != dossier.verwacht.datum.jaar,
        ms, antwoord?.inhoud ?: fout.orEmpty(),
    )
}

fun p95(waarden: List<Double>) = waarden.sorted()[ceil(0.95 * waarden.size).toInt() - 1]

private fun vraag(client: Ollama, dossier: Dossier): Uitslag {
    val start = System.nanoTime()
    var antwoord: Antwoord? = null
    var fout: String? = null
    try {
        antwoord = client.chat(systeemprompt, dossier.tekst, Instellingen(stream = true))
    } catch (e: OngeldigeUitvoer) {
        fout = e.message
    } catch (e: IOException) {
        fout = "I/O: ${e.message}"
    }
    return beoordeel(dossier, antwoord, fout, (System.nanoTime() - start) / 1e6)
}

/** Varianten om en om in blokken van 25, zodat opwarming van de Mac beide ongeveer even hard raakt. */
fun benchmark(setnaam: String, modellen: List<String>) {
    val set = leesSet(setnaam)
    val clients = modellen.map { Ollama(model = it) }
    val uitslagen = modellen.associateWith { mutableListOf<Uitslag>() }
    clients.forEach { it.ontlaad() }
    for ((nummer, blok) in set.chunked(25).withIndex()) {
        for (client in clients) {
            client.chat(systeemprompt, testmeldingen[0].tekst, Instellingen()) // laden telt niet mee
            blok.forEach { uitslagen.getValue(client.model).add(vraag(client, it)) }
            client.ontlaad()
            println("blok ${nummer + 1} klaar voor ${client.model}")
        }
    }
    val resultaten = File(map(), "resultaten").apply { mkdirs() }
    uitslagen.forEach { (model, lijst) ->
        File(resultaten, "$setnaam-${model.substringAfterLast('-', model).replace(':', '_')}.jsonl")
            .writeText(lijst.joinToString("") { json.writeValueAsString(it.alsMap()) + "\n" })
    }
    val rapport = rapport(setnaam, uitslagen)
    File(resultaten, "$setnaam-samenvatting.md").writeText(rapport)
    println(rapport)
}

private fun Uitslag.alsMap() = mapOf(
    "id" to id, "soort" to soort, "geldig" to geldig, "juist" to juist, "fouten" to fouten,
    "foutJaar" to foutJaar, "ms" to ms.toLong(), "uitvoer" to uitvoer,
)

fun rapport(setnaam: String, uitslagen: Map<String, List<Uitslag>>): String = buildString {
    fun rij(naam: String, waarde: (List<Uitslag>) -> String) =
        appendLine("| $naam | " + uitslagen.values.joinToString(" | ") { waarde(it) } + " |")
    appendLine("# Set $setnaam\n")
    appendLine("| Maatstaf | " + uitslagen.keys.joinToString(" | ") + " |")
    appendLine("|---|" + "---:|".repeat(uitslagen.size))
    rij("Geldige uitvoer") { l -> "${l.count { it.geldig }}/${l.size}" }
    rij("Alle velden juist") { l -> "${l.count { it.juist }}/${l.size}" }
    for (soort in uitslagen.values.first().map { it.soort }.distinct()) {
        rij("waarvan $soort") { l -> l.filter { it.soort == soort }.let { s -> "${s.count { it.juist }}/${s.size}" } }
    }
    for (veld in listOf("categorie", "datum", "object", "bedrag")) rij("Fout in $veld") { l -> "${l.count { veld in it.fouten }}" }
    rij("Gemiste bedragcorrecties") { l ->
        l.filter { it.soort == "correctie" }.let { s -> "${s.count { !it.geldig || "bedrag" in it.fouten }}/${s.size}" }
    }
    rij("Verzonnen of verkeerd jaartal") { l -> "${l.count { it.foutJaar }}" }
    rij("Mediaan totale tijd") { l -> "%.0f ms".format(mediaan(l.map { it.ms })) }
    rij("p95 totale tijd") { l -> "%.0f ms".format(p95(l.map { it.ms })) }
    rij("Doorvoer (een voor een)") { l -> "%.1f per minuut".format(l.size * 60_000 / l.sumOf { it.ms }) }
    rij("Verwerkingstijd 1000 meldingen") { l -> "%.0f minuten".format(l.sumOf { it.ms } / l.size * 1000 / 60_000) }
    appendLine("\n## Dossiers met een fout\n")
    val perId = uitslagen.values.map { l -> l.associateBy { it.id } }
    for (id in uitslagen.values.first().map { it.id }) {
        val regels = perId.map { it.getValue(id) }
        if (regels.all { it.juist }) continue
        appendLine("- $id: " + uitslagen.keys.zip(regels).joinToString("; ") { (model, u) ->
            "${model.substringAfter(':')} " + if (u.juist) "juist" else if (!u.geldig) "ongeldig" else "fout ${u.fouten} ${u.uitvoer.replace(Regex("\\s+"), " ")}"
        })
    }
}
