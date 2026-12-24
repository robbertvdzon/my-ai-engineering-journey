package nl.robbertvdzon.hkh.zoek

// Een stuk uit het archief. De datum is ISO-8601 en mag onvolledig zijn ("1980"), want niet elke bron heeft een dag.
data class Document(
    val id: String,
    val titel: String,
    val publicatiedatum: String,
    val tekst: String,
)
