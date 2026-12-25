package nl.robbertvdzon.hkh.zoek.cache

// Een vingerafdruk van de inhoud van een zoekindex. Verandert er iets in de documenten of de vectoren, dan verandert de vingerafdruk,
// en daarmee zijn alle bewaarde zoekresultaten van de oude index niet meer geldig.
interface IndexVersionProvider {
    fun version(): String
}
