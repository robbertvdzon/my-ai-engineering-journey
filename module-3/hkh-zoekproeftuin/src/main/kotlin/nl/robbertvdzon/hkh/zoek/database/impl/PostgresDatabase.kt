package nl.robbertvdzon.hkh.zoek.database.impl

import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.database.DatabaseSettings
import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.ConcurrentHashMap

// Eén verbinding per thread die blijft openstaan. Anders meet de benchmark vooral het opzetten van een verbinding,
// en zouden zoekmachines die tegelijk zoeken (hybrid search) op elkaar wachten.
// Een verbinding wordt nooit door twee threads tegelijk gebruikt.
class PostgresDatabase(private val settings: DatabaseSettings) : Database {
    private val connections = ConcurrentHashMap<Long, Connection>()

    override fun <T> withConnection(block: (Connection) -> T): T {
        val threadId = Thread.currentThread().threadId()
        val open = connections.compute(threadId) { _, existing ->
            existing?.takeUnless { it.isClosed } ?: DriverManager.getConnection(settings.url, settings.user, settings.password)
        }!!
        return block(open)
    }

    override fun close() {
        connections.values.forEach { it.close() }
        connections.clear()
    }
}
