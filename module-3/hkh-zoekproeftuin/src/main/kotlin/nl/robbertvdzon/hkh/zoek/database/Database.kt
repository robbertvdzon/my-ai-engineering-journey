package nl.robbertvdzon.hkh.zoek.database

import java.sql.Connection

// Toegang tot de database. Zoekmachines en de indexer kennen alleen dit, niet de driver.
interface Database : AutoCloseable {
    fun <T> withConnection(block: (Connection) -> T): T
}
