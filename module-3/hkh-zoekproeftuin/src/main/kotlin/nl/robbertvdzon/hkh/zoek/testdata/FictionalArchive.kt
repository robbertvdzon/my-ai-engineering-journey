package nl.robbertvdzon.hkh.zoek.testdata

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.SearchQuery
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion

// De vier fictieve bronnen van module 3. De vestiging na 1961 (F1 en F2 tegenover F4) is bewust tegenstrijdig.
val fictionalDocuments = listOf(
    Document("F1", "Na de optocht", "1963-06-12", "Na de optocht bezocht J. Veld de bakkerij De Molen aan de Kade 12."),
    Document("F2", "Advertentie bakkerij De Molen", "1962-03-03", "Bakkerij De Molen, Kade 12. Eigenaar P. Meer neemt bestellingen aan tot zaterdag."),
    Document("F3", "Felicitatie aan het team", "1963-04-10", "De trainer J. Veld uit Kade 12A feliciteerde het team."),
    Document("F4", "Herinnering van een oud-medewerker", "1980", "Volgens een oud-medewerker was de bakkerij al eind 1961 van de Kade naar de Markt verhuisd."),
)

// De zoektermen geven we voorlopig handmatig mee.
val referenceQuestions = listOf(
    ReferenceQuestion(SearchQuery("Welke zaak bezocht J. Veld?", listOf("veld", "optocht")), listOf("F1")),
    ReferenceQuestion(SearchQuery("Was de bezoeker eigenaar?", listOf("veld", "eigenaar", "bakkerij")), listOf("F1", "F2")),
    ReferenceQuestion(SearchQuery("Is de trainer dezelfde persoon?", listOf("trainer", "veld", "bezoeker")), listOf("F1", "F3")),
    ReferenceQuestion(
        SearchQuery("Welke bronnen spreken elkaar tegen over de vestiging?", listOf("bakkerij", "kade", "markt")),
        listOf("F1", "F2", "F4"),
    ),
    ReferenceQuestion(SearchQuery("Wat was de omzet in 1962?", listOf("omzet", "1962")), emptyList()),
)

// Grensgevallen voor de experimenten van R2p. De hoofdbenchmark gebruikt alleen F1–F4,
// zodat de vijf vragen steeds op dezelfde bronnen worden gemeten.
val boundaryDocuments = listOf(
    Document("F5", "Bewoner Oostrum", "1965", "De heer Oostrum woonde aan de Kade 12."),
    Document("F6", "Bewoner Oostrom", "1966", "De heer Oostrom woonde aan de Kade 12A."),
    Document("F7", "Winkeliers", "1967", "Verschillende winkeliers bezochten de bakkerijen."),
    // De regelovergang staat midden in het woord, zoals een OCR-scan van een krant dat geeft.
    Document("F8", "Opening bakkerij", "1962", "De bak-\nkerij werd in 1962 geopend."),
)

val extendedDocuments = fictionalDocuments + boundaryDocuments
