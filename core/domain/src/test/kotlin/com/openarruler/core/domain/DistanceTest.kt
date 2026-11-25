package com.openarruler.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DistanceTest {

    @Test
    fun `converts meters to centimeters correctly`() {
        val distance = Distance.fromMeters(1.5f)
        assertEquals(150.0f, distance.inCentimeters, 1e-4f)
    }

    @Test
    fun `converts meters to inches correctly`() {
        val distance = Distance.fromMeters(0.0254f)
        assertEquals(1.0f, distance.inInches, 1e-4f)
    }

    @Test
    fun `converts meters to feet correctly`() {
        val distance = Distance.fromMeters(0.3048f)
        assertEquals(1.0f, distance.inFeet, 1e-4f)
    }

    @Test
    fun `creates distance from centimeters`() {
        val distance = Distance.fromCentimeters(100.0f)
        assertEquals(1.0f, distance.inMeters, 1e-4f)
    }

    @Test
    fun `adds two distances together`() {
        val first = Distance.fromCentimeters(50.0f)
        val second = Distance.fromCentimeters(32.5f)

        val total = first + second

        assertEquals(82.5f, total.inCentimeters, 1e-4f)
        assertEquals(0.825f, total.inMeters, 1e-4f)
    }

    @Test
    fun `creates distance from inches and feet consistently`() {
        val twelveInches = Distance.fromInches(12.0f)
        val oneFoot = Distance.fromFeet(1.0f)

        assertEquals(0.3048f, twelveInches.inMeters, 1e-4f)
        assertEquals(1.0f, twelveInches.inFeet, 1e-4f)
        assertEquals(12.0f, oneFoot.inInches, 1e-4f)
        assertEquals(30.48f, oneFoot.inCentimeters, 1e-3f)
    }
}
