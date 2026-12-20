package nl.robbertvdzon.proeftuin

data class Meting(
    val melding: String,
    val eersteFragmentMs: Double?,
    val totaalMs: Double,
    val meetvelden: Meetvelden,
    /** Leeg als alle velden kloppen. */
    val afwijkingen: List<String>,
)

fun mediaan(waarden: List<Double>): Double {
    val s = waarden.sorted()
    return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
}

private fun meetEen(client: Ollama, test: Testmelding): Meting {
    var eerste: Long? = null
    val start = System.nanoTime()
    val antwoord = client.chat(systeemprompt, test.tekst, Instellingen(stream = true), bijRegel = { regel ->
        if (eerste == null && regel.isNotBlank() && json.readTree(regel).path("message").path("content").asText("").isNotEmpty()) {
            eerste = System.nanoTime()
        }
    })
    val fouten = try {
        afwijkingen(valideer(antwoord), test.verwacht)
    } catch (e: OngeldigeUitvoer) {
        listOf("ongeldig: ${e.message}")
    }
    val totaal = (System.nanoTime() - start) / 1e6
    return Meting(test.naam, eerste?.let { (it - start) / 1e6 }, totaal, antwoord.meetvelden, fouten)
}

private fun toon(label: String, m: Meting) = println(
    "%-6s %-11s eerste=%.0f ms totaal=%.0f ms laden=%.0f ms tokens=%d tok/s=%.1f cache=%d/%d %s".format(
        label, m.melding, m.eersteFragmentMs ?: Double.NaN, m.totaalMs, m.meetvelden.laadNs / 1e6,
        m.meetvelden.uitvoerTokens, m.meetvelden.tokensPerSeconde,
        m.meetvelden.promptUitCache, m.meetvelden.promptTokens,
        if (m.afwijkingen.isEmpty()) "JUIST" else "FOUT ${m.afwijkingen}",
    )
)

/** Een koude aanvraag (model vooraf uit het geheugen halen) en daarna drie rondes warm, een voor een. */
fun meet(client: Ollama) {
    toon("koud", meetEen(client, testmeldingen[0]))
    val warm = (1..3).flatMap { ronde -> testmeldingen.map { test -> meetEen(client, test).also { toon("warm$ronde", it) } } }
    println(
        "MEDIAAN eerste=%.0f ms totaal=%.0f ms tok/s=%.1f juist=%d/%d".format(
            mediaan(warm.mapNotNull { it.eersteFragmentMs }),
            mediaan(warm.map { it.totaalMs }),
            mediaan(warm.map { it.meetvelden.tokensPerSeconde }),
            warm.count { it.afwijkingen.isEmpty() }, warm.size,
        )
    )
}
