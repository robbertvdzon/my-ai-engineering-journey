package nl.robbertvdzon.hkh.zoek.text

// Maakt van de originele tekst de zoektekst. De originele tekst blijft apart bewaard.
interface TextNormalizer {
    fun normalize(original: String): String
}
