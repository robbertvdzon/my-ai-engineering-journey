package nl.robbertvdzon.hkh.zoek.cache.impl

// Begrensde cache die de langst ongebruikte entry weggooit. Veilig voor gebruik vanuit meerdere threads.
class LruCache<K, V>(private val maxEntries: Int) {
    private val map = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>) = size > maxEntries
    }
    @Volatile var hits = 0L; private set
    @Volatile var misses = 0L; private set

    fun get(key: K): V? = synchronized(map) { map[key] }.also { if (it != null) hits++ else misses++ }
    fun put(key: K, value: V) { synchronized(map) { map[key] = value } }
    val size: Int get() = synchronized(map) { map.size }
}
