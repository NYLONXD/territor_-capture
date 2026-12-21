package com.genoma.territoryconqueror.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerIdTest {

    @Test
    fun `looks like XXXX-XXXX with no look-alike characters`() {
        val id = PlayerId.fromUid("dX9q3LmQe2RZbYc7Wf0aKp1sT4u2")
        assertTrue(id, Regex("[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}").matches(id))
    }

    @Test
    fun `the same account always gets the same ID`() {
        val uid = "dX9q3LmQe2RZbYc7Wf0aKp1sT4u2"
        assertEquals(PlayerId.fromUid(uid), PlayerId.fromUid(uid))
    }

    @Test
    fun `different accounts get different IDs`() {
        val ids = (1..2000).map { PlayerId.fromUid("uid-$it") }.toSet()
        assertEquals(2000, ids.size)
        assertNotEquals(PlayerId.fromUid("a"), PlayerId.fromUid("A"))
    }
}
