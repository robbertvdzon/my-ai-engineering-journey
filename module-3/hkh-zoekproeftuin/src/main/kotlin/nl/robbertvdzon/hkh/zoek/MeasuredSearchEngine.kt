package nl.robbertvdzon.hkh.zoek

// Een zoekmachine die uit meerdere stappen bestaat en die per stap een tijd kan geven,
// bijvoorbeeld vectorzoeken: eerst de vraag omzetten naar een vector, daarna zoeken in de database.
interface MeasuredSearchEngine : SearchEngine {
    // De tijden in milliseconden van de laatste aanroep van search, per stap. De volgorde blijft behouden.
    val lastStepTimingsMs: Map<String, Double>
}
