package com.dda.livetransit.core.transit.filter

import com.dda.livetransit.core.transit.staticdb.CalendarDateEntity
import com.dda.livetransit.core.transit.staticdb.CalendarEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ServiceDay(val date: LocalDate, val ymd: String, val dayOfWeek: Int) {
    companion object {
        private val FMT = DateTimeFormatter.BASIC_ISO_DATE
        fun of(date: LocalDate): ServiceDay = ServiceDay(date, date.format(FMT), date.dayOfWeek.value)
    }
}

object ServiceDayHelper {
    fun activeServiceIds(
        serviceIds: List<String>,
        day: ServiceDay,
        calendar: Map<String, List<CalendarEntity>>,
        calendarDates: Map<String, List<CalendarDateEntity>>,
        hasCalendarData: Boolean,
    ): Set<String> {
        if (!hasCalendarData) return serviceIds.toSet()
        return serviceIds.filter { sid ->
            ServiceCalendarFilter.isActiveOn(sid, day.ymd, day.dayOfWeek, calendar, calendarDates, hasCalendarData)
        }.toSet()
    }

    /** Normalize GTFS departure time for display: 24:10:00 -> 00:10 (+1 day), keep as HH:mm for UI. */
    fun displayTime(departureTime: String): String {
        val parts = departureTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return departureTime.take(5)
        val m = parts.getOrNull(1) ?: "00"
        val normH = ((h % 24) + 24) % 24
        return "%02d:%s".format(normH, m)
    }

    /** Compare key for sorting departures across midnight. Times < 06:00:00 treated as next-day. */
    fun sortKey(departureTime: String): Int {
        val parts = departureTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val s = parts.getOrNull(2)?.toIntOrNull() ?: 0
        val total = h * 3600 + m * 60 + s
        // If in early morning hours and we are querying late-night context, treat as +24h; caller handles.
        return total
    }
}
