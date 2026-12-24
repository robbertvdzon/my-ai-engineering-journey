package nl.robbertvdzon.hkh.zoek.archive

import nl.robbertvdzon.hkh.zoek.Document

// Leest de documenten van het echte archief. Wie ze nodig heeft, kent alleen dit, niet het bestandsformaat.
interface ArchiveLoader {
    // Een vaste selectie: bij elke aanroep dezelfde documenten in dezelfde volgorde.
    fun load(): List<Document>
}
