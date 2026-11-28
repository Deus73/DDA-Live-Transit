package com.dda.livetransit.core.transit.model

data class TransitRoute(
    val id: String,
    val shortName: String,
    val longName: String?,
    val operator: String,
    val mode: String = "BUS",
    val color: String? = null,
)
