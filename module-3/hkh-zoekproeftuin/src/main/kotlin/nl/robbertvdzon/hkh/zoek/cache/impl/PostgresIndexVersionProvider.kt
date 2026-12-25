package nl.robbertvdzon.hkh.zoek.cache.impl

import nl.robbertvdzon.hkh.zoek.cache.IndexVersionProvider
import nl.robbertvdzon.hkh.zoek.database.Database
import nl.robbertvdzon.hkh.zoek.index.impl.requireSafeName

// Aantal documenten plus een som van hashes over tekst en inhoudshash van de vectoren. Een wijziging, toevoeging of verwijdering
// verandert de som. De som wordt hooguit elke `ttlMs` opnieuw berekend: bij 20.000 documenten kost dat tientallen milliseconden,
// te veel voor elke zoekactie. Een wijziging wordt dus uiterlijk `ttlMs` later opgemerkt; ttlMs = 0 controleert elke keer.
class PostgresIndexVersionProvider(
    private val database: Database,
    private val schema: String,
    private val ttlMs: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) : IndexVersionProvider {

    @Volatile private var cached: Pair<Long, String>? = null

    override fun version(): String {
        val known = cached
        val now = clock()
        if (known != null && now - known.first < ttlMs) return known.second
        val fresh = compute()
        cached = now to fresh
        return fresh
    }

    private fun compute(): String = database.withConnection { c ->
        val s = requireSafeName(schema)
        c.createStatement().use { st ->
            val documents = st.executeQuery("SELECT count(*), coalesce(sum(hashtextextended(search_text, 0)), 0) FROM $s.documents").use { it.next(); "${it.getLong(1)}:${it.getString(2)}" }
            val hasVectors = st.executeQuery("SELECT to_regclass('$s.document_embeddings') IS NOT NULL").use { it.next(); it.getBoolean(1) }
            val vectors = if (hasVectors) st.executeQuery("SELECT coalesce(sum(hashtextextended(content_hash, 0)), 0) FROM $s.document_embeddings").use { it.next(); it.getString(1) } else "-"
            "$documents/$vectors"
        }
    }
}
