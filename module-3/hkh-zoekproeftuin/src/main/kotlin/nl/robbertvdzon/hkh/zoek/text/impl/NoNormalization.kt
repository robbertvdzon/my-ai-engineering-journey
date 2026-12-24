package nl.robbertvdzon.hkh.zoek.text.impl

import nl.robbertvdzon.hkh.zoek.text.TextNormalizer

// De zoektekst is gelijk aan de originele tekst.
class NoNormalization : TextNormalizer {
    override fun normalize(original: String) = original
}
