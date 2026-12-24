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
