package nl.robbertvdzon.hkh.zoek

// De score is een Double: elke techniek heeft zijn eigen schaal (punten, ts_rank_cd, gelijkenis).
// Scores van verschillende zoekmachines zijn dus niet met elkaar te vergelijken, alleen de volgorde per zoekmachine.
data class SearchResult(
    val document: Document,
    val score: Double,
    // Het stuk tekst dat het resultaat opleverde, voor zoekmachines die op fragmenten zoeken. Anders null.
    val fragment: String? = null,
)
