package com.dda.livetransit.core.transit.model

data class FeedStatus(
    val source: String,
    val ok: Boolean,
    val lastSuccessEpochSeconds: Long? = null,
    val lastError: String? = null,
    val vehicleCount: Int = 0,
)
