package com.geosnap.android.core.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HaversineCalculatorTest {

    @Test
    fun `identical coordinates return zero meters`() {
        val distance = HaversineCalculator.roundedDistanceInMeters(
            40.4168,
            -3.7038,
            40.4168,
            -3.7038,
        )
        assertEquals(0L, distance)
    }

    @Test
    fun `known distance in Madrid matches expected Haversine meters`() {
        // Puerta del Sol (40.4168, -3.7038) -> Plaza Mayor aprox. (~300-400 m)
        val distance = HaversineCalculator.roundedDistanceInMeters(
            40.4168,
            -3.7038,
            40.4155,
            -3.7074,
        )
        assertTrue("Expected ~330m, got $distance", distance in 300L..360L)
    }
}
