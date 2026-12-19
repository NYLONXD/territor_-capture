package com.genoma.territoryconqueror.core.input

import com.genoma.territoryconqueror.core.engine.HumanSteering
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.testutil.Scenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InputTest {

    @Test
    fun `dead zone ignores tiny drags`() {
        assertTrue(JoystickMath.heading(5f, 3f, radius = 100f).isNaN())
        assertTrue(JoystickMath.heading(50f, 30f, radius = 0f).isNaN())
    }

    @Test
    fun `the joystick points anywhere, diagonals included`() {
        assertEquals(Heading.RIGHT, JoystickMath.heading(80f, 0f, 100f), 1e-5f)
        assertEquals(Heading.UP, JoystickMath.heading(0f, -300f, 100f), 1e-5f)
        assertEquals((Math.PI / 4).toFloat(), JoystickMath.heading(40f, 40f, 100f), 1e-5f)
    }

    @Test
    fun `a quick flick is finished after letting go`() {
        var held = Heading.NONE
        val s = Scenario()
        s.park(AI_ONE, 80, 40)
        s.park(AI_TWO, 80, 60)
        s.own(HUMAN, 20, 20, 70, 80)
        s.place(HUMAN, 40f, 50f, Heading.RIGHT)
        s.steer[HUMAN].delegate = HumanSteering({ held })

        held = Heading.DOWN
        s.steps(1)
        held = Heading.NONE // let go immediately
        s.steps(30)
        assertEquals(Heading.DOWN, s.player(HUMAN).heading, 0.02f)

        // And then it simply keeps going straight.
        s.steps(10)
        assertEquals(Heading.DOWN, s.player(HUMAN).heading, 0.02f)
    }
}
