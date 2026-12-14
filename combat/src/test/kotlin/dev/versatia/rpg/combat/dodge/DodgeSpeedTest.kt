package dev.versatia.rpg.combat.dodge

import kotlin.test.Test
import kotlin.test.assertEquals

class DodgeSpeedTest {
    @Test
    fun `vanilla speed keeps the dodge`() = assertEquals(1.0, DodgeSpeed.factor(0.1), 1e-9)

    @Test
    fun `a slower player dodges shorter`() = assertEquals(0.8, DodgeSpeed.factor(0.08), 1e-9)

    @Test
    fun `a faster player dodges further`() = assertEquals(1.5, DodgeSpeed.factor(0.15), 1e-9)

    @Test
    fun `sprinting does not count`() = assertEquals(1.0, DodgeSpeed.factor(0.13, sprint = 0.3), 1e-9)
}
