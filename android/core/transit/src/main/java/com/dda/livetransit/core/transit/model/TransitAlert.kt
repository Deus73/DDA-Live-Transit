package com.dda.livetransit.core.transit.model

data class TransitAlert(
    val id: String,
    val routeId: String?,
    val stopId: String?,
    val title: String,
    val description: String?,
    val severity: String? = null,
    val source: String,
)
