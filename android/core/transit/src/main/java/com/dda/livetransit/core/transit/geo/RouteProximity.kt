package com.dda.livetransit.core.transit.geo

import kotlin.math.cos
import kotlin.math.sqrt

object RouteProximity {
    fun minDistanceMetersToRoute(userLat: Double, userLon: Double, routeShapes: List<List<Pair<Double, Double>>>): Double? {
        var min = Double.MAX_VALUE
        for (shape in routeShapes) {
            for (i in 0 until shape.size - 1) {
                val (lat1, lon1) = shape[i]
                val (lat2, lon2) = shape[i + 1]
                val d = distancePointToSegmentMeters(userLat, userLon, lat1, lon1, lat2, lon2)
                if (d < min) min = d
            }
        }
        return if (min == Double.MAX_VALUE) null else min
    }

    fun distancePointToSegmentMeters(pLat: Double, pLon: Double, aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
        val latScale = 111320.0
        val lonScale = 111320.0 * cos(Math.toRadians((aLat + bLat + pLat) / 3.0))
        val bx = (bLon - aLon) * lonScale
        val by = (bLat - aLat) * latScale
        val px = (pLon - aLon) * lonScale
        val py = (pLat - aLat) * latScale
        val ab2 = bx * bx + by * by
        val t = if (ab2 <= 0.0) 0.0 else ((px * bx + py * by) / ab2).coerceIn(0.0, 1.0)
        val cx = t * bx
        val cy = t * by
        val dx = px - cx
        val dy = py - cy
        return sqrt(dx * dx + dy * dy)
    }
}
