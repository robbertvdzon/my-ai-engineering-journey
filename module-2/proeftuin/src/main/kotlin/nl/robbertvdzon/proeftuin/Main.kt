package nl.robbertvdzon.proeftuin

import kotlin.time.measureTimedValue

private var ollama = Ollama()

fun main(args: Array<String>) {
    if (args.firstOrNull() == "bench") {
        require(args.size >= 3) { "Gebruik: bench <setnaam> <modeltag> [<modeltag>...]" }
        return benchmark(args[1], args.drop(2))
    }
    if (args.firstOrNull() == "b7") {
        require(args.size == 2) { "Gebruik: b7 <label van de draaiende serverconfiguratie>" }
        return b7(args[1])
    }
    if (args.firstOrNull() == "scoor") return scoorAdapter()
    if (args.firstOrNull() == "maakdata") return maakTrainingsdata()
    args.getOrNull(1)?.let { ollama = Ollama(model = it) }
    when (val proef = args.firstOrNull() ?: "alles") {
        "meet" -> meet(ollama)
        "schemacheck" -> schemacheck()
        "vergelijk" -> vergelijk()
        "sampling" -> sampling()
        "stream" -> stream()
        "alles" -> { schemacheck(); vergelijk(); sampling(); stream() }
        else -> println("Onbekende proef '$proef'. Kies: schemacheck, vergelijk, sampling, stream, meet of alles (optioneel gevolgd door een modeltag).")
    }
}

internal fun run(label: String, test: Testmelding, inst: Instellingen, client: Ollama = ollama) {
    println("\n[$label] ${test.naam}: $inst")
    try {
        val (antwoord, duur) = measureTimedValue { client.chat(systeemprompt, test.tekst, inst) }
        println("  uitvoer (${duur.inWholeMilliseconds} ms, ${antwoord.fragmenten} fragment(en), stop=${antwoord.stopreden}): " +
            antwoord.inhoud.replace(Regex("\\s*\\n\\s*"), " "))
        val extractie = valideer(antwoord)
        val fouten = afwijkingen(extractie, test.verwacht)
        println("  contract: GELDIG")
        println("  applicatie: " + if (jaarStaatInMelding(extractie, test.tekst)) "GEACCEPTEERD" else "AFGEWEZEN, jaar staat niet in de melding")
        println("  inhoud: " + if (fouten.isEmpty()) "JUIST" else "FOUT $fouten")
    } catch (e: OngeldigeUitvoer) {
        println("  contract: ONGELDIG (${e.message})")
    }
}

/** Controleert of Ollama het format-veld echt afdwingt: de prompt weet niets van dit schema. */
private fun schemacheck() {
    val schema = mapOf(
        "type" to "object",
        "properties" to mapOf("controle" to mapOf("type" to "string", "enum" to listOf("schema-actief"))),
        "required" to listOf("controle"),
        "additionalProperties" to false,
    )
    val antwoord = ollama.chat("Antwoord in een korte zin.", "Hoe gaat het?", Instellingen(), schema)
    val actief = runCatching { json.readTree(antwoord.inhoud)["controle"].asText() == "schema-actief" }.getOrDefault(false)
    println("[schemacheck] schema wordt ${if (actief) "AFGEDWONGEN" else "GENEGEERD"}: ${antwoord.inhoud}")
}

private fun vergelijk() {
    for (schema in listOf(false, true)) {
        testmeldingen.forEach { run(if (schema) "met schema" else "zonder schema", it, Instellingen(schema = schema)) }
    }
}

private fun sampling() {
    val test = testmeldingen[1]
    val basis = Instellingen(temperature = 1.0, topK = 40, topP = 0.95, seed = 42)
    run("sampling basis", test, basis)
    run("sampling top_k=3", test, basis.copy(topK = 3))
    run("sampling top_p=0.5", test, basis.copy(topP = 0.5))
}

private fun stream() {
    val test = testmeldingen[1]
    run("streaming", test, Instellingen(stream = true))
    run("streaming met tokenlimiet", test, Instellingen(stream = true, numPredict = 10))
}
