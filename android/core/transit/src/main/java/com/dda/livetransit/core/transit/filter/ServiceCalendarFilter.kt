package com.dda.livetransit.core.transit.filter

import com.dda.livetransit.core.transit.staticdb.CalendarDateEntity
import com.dda.livetransit.core.transit.staticdb.CalendarEntity

object ServiceCalendarFilter {
    fun isActiveOn(serviceId: String?, ymd: String, dayOfWeek: Int, calendar: Map<String, List<CalendarEntity>>, calendarDates: Map<String, List<CalendarDateEntity>>, hasCalendarData: Boolean): Boolean {
        val sid = serviceId ?: return true
        if (!hasCalendarData) return true
        val exceptions = calendarDates[sid].orEmpty()
        if (exceptions.any { it.exceptionType == 1 }) return true
        if (exceptions.any { it.exceptionType == 2 }) return false
        val entries = calendar[sid].orEmpty()
        if (entries.isEmpty()) return !hasCalendarData
        return entries.any { e ->
            val inRange = ymd >= e.startDate && ymd <= e.endDate
            val dayOk = when (dayOfWeek) { 1 -> e.monday; 2 -> e.tuesday; 3 -> e.wednesday; 4 -> e.thursday; 5 -> e.friday; 6 -> e.saturday; else -> e.sunday }
            inRange && dayOk
        }
    }
}
