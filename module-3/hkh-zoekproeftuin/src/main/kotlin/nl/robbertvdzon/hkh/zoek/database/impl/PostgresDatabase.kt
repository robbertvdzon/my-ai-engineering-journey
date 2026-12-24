package nl.robbertvdzon.hkh.zoek.database.impl

import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.database.DatabaseSettings
import java.sql.Connection
import java.sql.DriverManager

// Eén verbinding die blijft openstaan. Anders meet de benchmark vooral het opzetten van een verbinding.
// Niet geschikt voor meerdere threads tegelijk; dat is in de proeftuin ook niet nodig.
class PostgresDatabase(private val settings: DatabaseSettings) : Database {
    private var connection: Connection? = null

    @Synchronized
    override fun <T> withConnection(block: (Connection) -> T): T {
        val open = connection?.takeUnless { it.isClosed }
            ?: DriverManager.getConnection(settings.url, settings.user, settings.password).also { connection = it }
        return block(open)
    }

    @Synchronized
    override fun close() {
        connection?.close()
        connection = null
    }
}
