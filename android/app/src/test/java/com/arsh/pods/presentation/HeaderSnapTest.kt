package com.arsh.pods.presentation

import com.arsh.pods.presentation.components.headerRest
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderSnapTest {
    // The header travels from 0 (open) to -600 (closed). Moving the finger up is a negative velocity.
    private fun rest(offset: Float, velocity: Float) = headerRest(offset, -600f, velocity, 400f)

    @Test
    fun letGoStillAndItGoesToTheNearerEnd() {
        assertEquals(0f, rest(-100f, 0f))
        assertEquals(-600f, rest(-400f, 0f))
    }

    @Test
    fun aFlickDecidesEvenAfterAShortDrag() {
        assertEquals(-600f, rest(-60f, -900f))
        assertEquals(0f, rest(-540f, 900f))
    }

    @Test
    fun aSlowDriftIsNotAFlick() {
        assertEquals(0f, rest(-100f, -200f))
        assertEquals(-600f, rest(-500f, 200f))
    }
}
