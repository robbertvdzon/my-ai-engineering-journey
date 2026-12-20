package nl.robbertvdzon.proeftuin

import java.io.File

/** Een chat per regel in het formaat van MLX LM: taakregels, melding en het volledige referentieantwoord. */
fun chatregel(dossier: Dossier): String {
    val v = dossier.verwacht
    val antwoord = json.writeValueAsString(
        linkedMapOf(
            "categorie" to v.categorie,
            "datum" to linkedMapOf("dag" to v.datum.dag, "maand" to v.datum.maand, "jaar" to v.datum.jaar),
            "object" to v.objectNaam,
            "bedrag" to v.bedrag,
        )
    )
    val berichten = listOf("system" to systeemprompt, "user" to dossier.tekst, "assistant" to antwoord)
    return json.writeValueAsString(mapOf("messages" to berichten.map { (rol, inhoud) -> mapOf("role" to rol, "content" to inhoud) }))
}

/** Schrijft train.jsonl en valid.jsonl. De eindset gaat bewust niet naar de datamap van de training. */
fun maakTrainingsdata() {
    val doel = File("module-2").takeIf { it.isDirectory }?.resolve("adapter/data") ?: File("../adapter/data")
    doel.mkdirs()
    for (naam in listOf("train", "valid")) {
        val set = leesSet("b6-$naam")
        doel.resolve("$naam.jsonl").writeText(set.joinToString("") { chatregel(it) + "\n" })
        println("${doel.resolve("$naam.jsonl").path}: ${set.size} chats")
    }
}
