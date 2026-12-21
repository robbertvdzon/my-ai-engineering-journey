package nl.robbertvdzon.proeftuin

import java.io.File

/** Beoordeelt de uitvoer van genereer.py met dezelfde regels als de benchmark van B5. */
fun scoorAdapter() {
    val map = File("module-2").takeIf { it.isDirectory }?.resolve("adapter/resultaten") ?: File("../adapter/resultaten")
    val set = leesSet("b6-eind")
    val uitslagen = listOf("zonder-adapter", "met-adapter").associateWith { naam ->
        val regels = map.resolve("$naam.jsonl").readLines().map { json.readTree(it) }.associateBy { it["id"].asText() }
        set.map { dossier ->
            val r = regels.getValue(dossier.id)
            val antwoord = Antwoord(r["uitvoer"].asText(), true, r["stop"].asText(), 1)
            beoordeel(dossier, antwoord, null, r["ms"].asDouble())
        }
    }
    val rapport = adapterRapport(set, uitslagen.getValue("zonder-adapter"), uitslagen.getValue("met-adapter"))
    map.resolve("samenvatting.md").writeText(rapport)
    println(rapport)
}

private fun categorieJuist(u: Uitslag) = u.geldig && "categorie" !in u.fouten

fun adapterRapport(set: List<Dossier>, zonder: List<Uitslag>, met: List<Uitslag>): String = buildString {
    fun rij(naam: String, tel: (Uitslag) -> Boolean) = appendLine("| $naam | ${zonder.count(tel)} | ${met.count(tel)} |")
    appendLine("| Maatstaf (${set.size} einddossiers) | Zonder adapter | Met adapter |")
    appendLine("|---|---:|---:|")
    rij("Geldige JSON volgens het contract") { it.geldig }
    rij("Categorie juist") { categorieJuist(it) }
    rij("Alle velden juist") { it.juist }
    rij("Bedragfouten") { "bedrag" in it.fouten }
    rij("Datumfouten") { "datum" in it.fouten }
    rij("Objectfouten") { "object" in it.fouten }
    val paren = set.indices.map { Triple(set[it], zonder[it], met[it]) }
    appendLine("\nCategorie hersteld: ${paren.count { !categorieJuist(it.second) && categorieJuist(it.third) }}, " +
        "nieuw fout: ${paren.count { categorieJuist(it.second) && !categorieJuist(it.third) }}")
    appendLine("\n| Dossier | Verwacht | Zonder | Met |")
    appendLine("|---|---|---|---|")
    fun kort(u: Uitslag) = if (!u.geldig) "ongeldig" else json.readTree(u.uitvoer)["categorie"].asText() +
        if (u.juist) " ✓" else " (fout: ${u.fouten.joinToString()})"
    for ((d, z, m) in paren) appendLine("| ${d.id} | ${d.verwacht.categorie} | ${kort(z)} | ${kort(m)} |")
}
