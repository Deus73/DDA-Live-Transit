package com.dda.livetransit.core.transit.api

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Url

interface GtfsRtApi {
    @GET
    suspend fun getFeed(@Url url: String): ResponseBody
}
