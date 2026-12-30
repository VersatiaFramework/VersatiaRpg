package dev.versatia.rpg.stats.points

import dev.versatia.database.DatabaseFuture
import dev.versatia.database.store.KeyedStore
import java.lang.reflect.Proxy
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoadedPointsTest {
    private val id = UUID.randomUUID()

    /** What the store caches; clearing it is what the store does to values nobody read for its idle-expiry. */
    private val cache = HashMap<UUID, CharacterPoints>()
    private val saved = ArrayList<CharacterPoints?>()

    private val future = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(DatabaseFuture::class.java)) { proxy, _, _ -> proxy }

    @Suppress("UNCHECKED_CAST")
    private val store = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(KeyedStore::class.java)) { _, method, args ->
        when (method.name) {
            "get" -> cache[args[0]]
            "set" -> cache.set(args[0] as UUID, args[1] as CharacterPoints)
            "save" -> future.also { saved += cache[args[0]] }
            else -> error("unexpected ${method.name}")
        }
    } as KeyedStore<UUID, CharacterPoints>

    private val points = LoadedPoints(store)

    private fun load(value: CharacterPoints) {
        cache[id] = value
        points.loaded(id, value)
    }

    @Test
    fun `points stay after the store has forgotten them, and are still changed and saved`() {
        load(CharacterPoints(id, strength = 4))
        cache.clear()
        assertEquals(PointsState.LOADED, points.stateOf(id))
        assertEquals(4, points[id]?.strength)
        assertTrue(points.change(id) { it.with(PointStat.AGILITY, 2) })
        val expected = CharacterPoints(id, agility = 2, strength = 4)
        assertEquals(expected, points[id])
        assertEquals(listOf<CharacterPoints?>(expected), saved)
    }

    @Test
    fun `a failed load is told apart from one under way, until it is tried again`() {
        points.loading(id)
        assertEquals(PointsState.LOADING, points.stateOf(id))
        points.failed(id)
        assertEquals(PointsState.FAILED, points.stateOf(id))
        points.loading(id)
        assertEquals(PointsState.LOADING, points.stateOf(id))
        load(CharacterPoints(id))
        points.failed(id)
        assertEquals(PointsState.LOADED, points.stateOf(id))
    }

    @Test
    fun `a change made while a load was on its way is kept`() {
        load(CharacterPoints(id))
        points.change(id) { it.with(PointStat.STRENGTH, 3) }
        points.loaded(id, CharacterPoints(id))
        assertEquals(3, points[id]?.strength)
    }

    @Test
    fun `points not loaded, or dropped, are neither there nor changed`() {
        assertFalse(points.change(id) { it.with(PointStat.STRENGTH, 3) })
        load(CharacterPoints(id))
        points.drop(id)
        assertNull(points[id])
        assertFalse(points.change(id) { it })
        assertTrue(saved.isEmpty())
    }
}
