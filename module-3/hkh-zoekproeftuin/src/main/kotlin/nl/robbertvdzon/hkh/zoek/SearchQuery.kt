package nl.robbertvdzon.hkh.zoek

// De vraag blijft bewaard voor weergave. Gezocht wordt alleen op de zoektermen.
data class SearchQuery(
    val vraag: String,
    val zoektermen: List<String>,
)
