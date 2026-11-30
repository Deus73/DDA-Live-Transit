package com.dda.livetransit.core.transit.filter

import com.dda.livetransit.core.transit.staticdb.CalendarDateEntity
import com.dda.livetransit.core.transit.staticdb.CalendarEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceCalendarFilterTest {
    private fun cal(serviceId: String, dow: Int, start: String = "20260101", end: String = "20261231") = CalendarEntity(
        serviceId = serviceId,
        monday = dow == 1, tuesday = dow == 2, wednesday = dow == 3, thursday = dow == 4, friday = dow == 5, saturday = dow == 6, sunday = dow == 7,
        startDate = start, endDate = end, source = "test"
    )

    @Test fun activeWhenNoCalendarData() {
        assertTrue(ServiceCalendarFilter.isActiveOn("s1", "20260615", 1, emptyMap(), emptyMap(), hasCalendarData = false))
    }

    @Test fun activeOnMatchingDay() {
        val cal = mapOf("s1" to listOf(cal("s1", 1)))
        assertTrue(ServiceCalendarFilter.isActiveOn("s1", "20260615", 1, cal, emptyMap(), hasCalendarData = true))
    }

    @Test fun inactiveOnNonMatchingDay() {
        val cal = mapOf("s1" to listOf(cal("s1", 1)))
        assertFalse(ServiceCalendarFilter.isActiveOn("s1", "20260615", 2, cal, emptyMap(), hasCalendarData = true))
    }

    @Test fun exceptionType1Adds() {
        val cal = mapOf("s1" to listOf(cal("s1", 1)))
        val dates = mapOf("s1" to listOf(CalendarDateEntity(serviceId = "s1", date = "20260616", exceptionType = 1, source = "test")))
        assertTrue(ServiceCalendarFilter.isActiveOn("s1", "20260616", 2, cal, dates, hasCalendarData = true))
    }

    @Test fun exceptionType2Removes() {
        val cal = mapOf("s1" to listOf(cal("s1", 1)))
        val dates = mapOf("s1" to listOf(CalendarDateEntity(serviceId = "s1", date = "20260615", exceptionType = 2, source = "test")))
        assertFalse(ServiceCalendarFilter.isActiveOn("s1", "20260615", 1, cal, dates, hasCalendarData = true))
    }
}
