package nl.robbertvdzon.hkh.zoek.benchmark

import nl.robbertvdzon.hkh.zoek.SearchQuery

// Een referentievraag met de bronnen die een goed antwoord nodig heeft.
// Lege lijst: er is geen bron met het antwoord, dus er valt niets te dekken.
data class ReferenceQuestion(
    val query: SearchQuery,
    val requiredSourceIds: List<String>,
)
