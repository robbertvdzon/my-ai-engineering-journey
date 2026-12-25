package nl.robbertvdzon.hkh.zoek.cache.impl

import nl.robbertvdzon.hkh.zoek.embedding.EmbeddingService

// Bewaart vraagvectoren. De sleutel is model + tekst: een ander model geeft andere vectoren, dus nooit een vector van een
// ander model teruggeven. Teksten die nog niet bekend zijn, gaan in één keer naar het onderliggende model.
class CachingEmbeddingService(private val delegate: EmbeddingService, maxEntries: Int = 1000) : EmbeddingService {
    override val model: String get() = delegate.model
    val cache = LruCache<String, FloatArray>(maxEntries)

    override fun embed(texts: List<String>): List<FloatArray> {
        val known = texts.map { cache.get(key(it)) }
        val missing = texts.indices.filter { known[it] == null }
        val computed = if (missing.isEmpty()) emptyList() else delegate.embed(missing.map { texts[it] })
        missing.forEachIndexed { i, index -> cache.put(key(texts[index]), computed[i]) }
        val byIndex = missing.zip(computed).toMap()
        return texts.indices.map { known[it] ?: byIndex.getValue(it) }
    }

    private fun key(text: String) = "${delegate.model}\u0000$text"
}
