package dev.versatia.rpg.combat.dodge

import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.bukkit.util.Vector

class DodgeDirectionsTest {
    private fun assertNear(expected: Vector, actual: Vector?) {
        requireNotNull(actual)
        assertEquals(expected.x, actual.x, 1e-9)
        assertEquals(expected.y, actual.y, 1e-9)
        assertEquals(expected.z, actual.z, 1e-9)
    }

    @Test
    fun `no key or opposite keys point nowhere`() {
        assertNull(DodgeDirections.of(0.0, 0.0, 0f))
        assertNull(DodgeDirections.of(1.0 - 1.0, 1.0 - 1.0, 45f))
    }

    // Yaw 0 faces south (+z): its right is west (-x)
    @Test
    fun `facing south, forward is south and right is west`() {
        assertNear(Vector(0, 0, 1), DodgeDirections.of(1.0, 0.0, 0f))
        assertNear(Vector(-1, 0, 0), DodgeDirections.of(0.0, -1.0, 0f))
        assertNear(Vector(1, 0, 0), DodgeDirections.of(0.0, 1.0, 0f))
        assertNear(Vector(0, 0, -1), DodgeDirections.of(-1.0, 0.0, 0f))
    }

    // Yaw 90 faces west (-x): its right is north (-z)
    @Test
    fun `facing west, forward is west and right is north`() {
        assertNear(Vector(-1, 0, 0), DodgeDirections.of(1.0, 0.0, 90f))
        assertNear(Vector(0, 0, -1), DodgeDirections.of(0.0, -1.0, 90f))
    }

    @Test
    fun `two keys point between them at length 1`() {
        val half = 1 / sqrt(2.0)
        assertNear(Vector(-half, 0.0, half), DodgeDirections.of(1.0, -1.0, 0f))
    }
}
