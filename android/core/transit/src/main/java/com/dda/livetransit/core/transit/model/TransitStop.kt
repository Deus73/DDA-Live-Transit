package com.dda.livetransit.core.transit.model

data class TransitStop(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val lines: List<String> = emptyList(),
    val directions: List<String> = emptyList(),
)
