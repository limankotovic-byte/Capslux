package dev.kapsula.island.core.render

/** Two exact geometries, with no key allocation on a cache hit. */
internal class SurfaceGeometryCache<K, V : Any> {
    private data class Entry<K, V>(
        val width: Float,
        val height: Float,
        val density: Float,
        val kind: K,
        val value: V,
    ) {
        fun matches(w: Float, h: Float, d: Float, k: K): Boolean =
            width == w && height == h && density == d && kind == k
    }

    private var current: Entry<K, V>? = null
    private var previous: Entry<K, V>? = null

    fun find(width: Float, height: Float, density: Float, kind: K): V? {
        val first = current
        if (first != null && first.matches(width, height, density, kind)) return first.value
        val second = previous
        return if (second != null && second.matches(width, height, density, kind)) {
            previous = first
            current = second
            second.value
        } else {
            null
        }
    }

    fun put(width: Float, height: Float, density: Float, kind: K, value: V) {
        previous = current
        current = Entry(width, height, density, kind, value)
    }
}
