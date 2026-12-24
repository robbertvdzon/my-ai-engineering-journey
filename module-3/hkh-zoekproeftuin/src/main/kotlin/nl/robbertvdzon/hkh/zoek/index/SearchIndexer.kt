package nl.robbertvdzon.hkh.zoek.index

import nl.robbertvdzon.hkh.zoek.Document

interface SearchIndexer {
    // Maakt de index opnieuw en vult hem met deze documenten. Wat er stond, verdwijnt.
    fun build(settings: SearchIndexSettings, documents: List<Document>)
}
