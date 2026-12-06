package dev.kapsula.island.core.render

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class SurfaceGeometryCacheTest {
    @Test
    fun `alternating exact geometries retain both surfaces`() {
        val cache = SurfaceGeometryCache<String, Any>()
        val a = Any()
        val b = Any()
        cache.put(100f, 40f, 2f, "capsule", a)
        cache.put(120f, 40f, 2f, "capsule", b)
        repeat(20) {
            assertSame(a, cache.find(100f, 40f, 2f, "capsule"))
            assertSame(b, cache.find(120f, 40f, 2f, "capsule"))
        }
    }

    @Test
    fun `dimensions density and surface must match exactly`() {
        val cache = SurfaceGeometryCache<String, String>()
        cache.put(100f, 40f, 2f, "card", "geometry")
        assertNull(cache.find(100.01f, 40f, 2f, "card"))
        assertNull(cache.find(100f, 41f, 2f, "card"))
        assertNull(cache.find(100f, 40f, 3f, "card"))
        assertNull(cache.find(100f, 40f, 2f, "hero"))
        assertEquals("geometry", cache.find(100f, 40f, 2f, "card"))
    }

    @Test
    fun `cache evicts the least recently used geometry`() {
        val cache = SurfaceGeometryCache<String, String>()
        cache.put(100f, 40f, 2f, "card", "a")
        cache.put(120f, 40f, 2f, "card", "b")
        assertEquals("a", cache.find(100f, 40f, 2f, "card"))
        cache.put(140f, 40f, 2f, "card", "c")
        assertNull(cache.find(120f, 40f, 2f, "card"))
        assertEquals("a", cache.find(100f, 40f, 2f, "card"))
        assertEquals("c", cache.find(140f, 40f, 2f, "card"))
    }
}
