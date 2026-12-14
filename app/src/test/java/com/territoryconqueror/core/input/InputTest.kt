package com.territoryconqueror.core.input

import com.territoryconqueror.core.engine.HumanSteering
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.territoryconqueror.core.model.PlayerIds.HUMAN
import com.territoryconqueror.testutil.Scenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InputTest {

    @Test
    fun `dead zone ignores tiny drags`() {
        assertNull(JoystickMath.resolve(5f, 3f, radius = 100f, current = null))
    }

    @Test
    fun `dominant axis wins - no diagonals`() {
        assertEquals(Direction.RIGHT, JoystickMath.resolve(80f, 30f, 100f, null))
        assertEquals(Direction.UP, JoystickMath.resolve(-20f, -90f, 100f, null))
        assertEquals(Direction.LEFT, JoystickMath.resolve(-70f, 10f, 100f, null))
        assertEquals(Direction.DOWN, JoystickMath.resolve(10f, 70f, 100f, null))
    }

    @Test
    fun `hysteresis keeps the current axis near the diagonal`() {
        // Slightly more vertical than horizontal, but we were already moving right.
        assertEquals(Direction.RIGHT, JoystickMath.resolve(60f, 66f, 100f, Direction.RIGHT))
        // Clearly vertical: switch.
        assertEquals(Direction.DOWN, JoystickMath.resolve(40f, 80f, 100f, Direction.RIGHT))
    }

    @Test
    fun `quick flick is buffered until the next cell centre`() {
        var held: Direction? = null
        val s = Scenario()
        s.park(AI_ONE, 19, 0)
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 2, 2, 8, 8)
        s.place(HUMAN, 5, 5, Direction.RIGHT)
        val steering = HumanSteering({ held }, bufferTicks = 18)
        val p = s.player(HUMAN)

        s.steps(4)                                   // mid-cell, too late to turn now
        held = Direction.DOWN
        assertEquals(Direction.DOWN, steering.desiredDirection(s.world, p))
        held = null                                  // finger released immediately
        assertEquals(Direction.DOWN, steering.desiredDirection(s.world, p))
    }
}
