package nl.robbertvdzon.hkh.zoek.representation

// Wat van een artikel wordt omgezet in vectoren. De letters horen bij R7p.
enum class Representation(val letter: String, val description: String) {
    ORIGINAL("A", "originele tekst"),
    SUMMARY("B", "samenvatting"),
    TOPICS("C", "samenvatting per onderwerp"),
    FACTS("D", "afzonderlijke feiten"),
    FACTS_WITH_EVIDENCE("E", "feiten met hun bewijszin"),
}
