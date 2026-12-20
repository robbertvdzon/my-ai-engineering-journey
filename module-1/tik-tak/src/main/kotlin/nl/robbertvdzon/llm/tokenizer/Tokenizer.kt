package nl.robbertvdzon.llm.tokenizer

const val BEGIN_TOKEN = "<bos>" // begin van een reeks
const val END_TOKEN = "<eos>"   // einde van een reeks
const val UNKNOWN_TOKEN = "<unk>" // een woord dat niet in de woordenschat staat

// Zet tekst om naar token-ID's.
interface Tokenizer {
    // Alle tokens; het ID van een token is zijn positie in deze lijst.
    val vocabulary: List<String>

    // Een volledige reeks, met <bos> vooraan en <eos> achteraan.
    fun encode(text: String): List<Int>
}
