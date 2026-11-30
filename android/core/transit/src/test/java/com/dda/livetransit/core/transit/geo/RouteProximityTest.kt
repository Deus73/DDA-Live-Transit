package com.dda.livetransit.core.transit.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteProximityTest {
    @Test
    fun returnsNullForEmptyShapes() {
        assertNull(RouteProximity.minDistanceMetersToRoute(51.5, 3.6, emptyList()))
    }

    @Test
    fun pointOnSegmentIsNearZero() {
        val shapes = listOf(listOf(51.5 to 3.6, 51.5 to 3.7))
        val dist = RouteProximity.minDistanceMetersToRoute(51.5, 3.65, shapes)
        assertTrue(dist != null && dist < 20.0)
    }

    @Test
    fun pointFarFromRouteIsLarge() {
        val shapes = listOf(listOf(51.5 to 3.6, 51.5 to 3.7))
        val dist = RouteProximity.minDistanceMetersToRoute(52.0, 4.0, shapes)
        assertTrue(dist != null && dist > 10_000.0)
    }

    @Test
    fun choosesClosestSegmentAcrossShapes() {
        val shapes = listOf(
            listOf(51.0 to 3.0, 51.0 to 3.1),
            listOf(51.5 to 3.6, 51.5 to 3.7),
        )
        val dist = RouteProximity.minDistanceMetersToRoute(51.5001, 3.65, shapes)
        assertTrue(dist != null && dist < 200.0)
    }
}
