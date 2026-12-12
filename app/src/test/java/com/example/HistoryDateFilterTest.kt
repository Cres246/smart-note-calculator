package com.example

import com.example.ui.viewmodel.HistoryDateFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HistoryDateFilterTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int = 14): Long {
        return Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, day, hour, 30, 0)
        }.timeInMillis
    }

    @Test
    fun inactiveFilterMatchesEverything() {
        val filter = HistoryDateFilter()
        assertFalse(filter.isActive)
        assertTrue(filter.matchesTimestamp(utcMillis(2024, 1, 1), utc))
        assertTrue(filter.matchesTimestamp(utcMillis(2026, 12, 11), utc))
    }

    @Test
    fun yearOnlyFilterMatchesEntireYear() {
        val filter = HistoryDateFilter(year = 2026)
        assertTrue(filter.isActive)
        assertTrue(filter.matchesTimestamp(utcMillis(2026, 1, 1), utc))
        assertTrue(filter.matchesTimestamp(utcMillis(2026, 12, 31), utc))
        assertFalse(filter.matchesTimestamp(utcMillis(2025, 12, 31), utc))
    }

    @Test
    fun monthOnlyFilterMatchesMonthAcrossAnyYear() {
        val filter = HistoryDateFilter(month = 12)
        assertTrue(filter.isActive)
        assertTrue(filter.matchesTimestamp(utcMillis(2026, 12, 11), utc))
        assertTrue(filter.matchesTimestamp(utcMillis(2023, 12, 25), utc))
        assertFalse(filter.matchesTimestamp(utcMillis(2026, 11, 30), utc))
    }

    @Test
    fun yearAndMonthFilterMatchesSpecificMonth() {
        val filter = HistoryDateFilter(year = 2026, month = 5)
        assertTrue(filter.matchesTimestamp(utcMillis(2026, 5, 1), utc))
        assertTrue(filter.matchesTimestamp(utcMillis(2026, 5, 31), utc))
        assertFalse(filter.matchesTimestamp(utcMillis(2025, 5, 15), utc))
        assertFalse(filter.matchesTimestamp(utcMillis(2026, 6, 1), utc))
    }

    @Test
    fun fullDateAndDayOnlyFiltersWorkAccurately() {
        val full = HistoryDateFilter(year = 2024, month = 2, day = 29)
        assertTrue(full.matchesTimestamp(utcMillis(2024, 2, 29), utc))
        assertFalse(full.matchesTimestamp(utcMillis(2024, 2, 28), utc))
        assertFalse(full.matchesTimestamp(utcMillis(2025, 2, 28), utc))

        val dayOnly = HistoryDateFilter(day = 15)
        assertTrue(dayOnly.matchesTimestamp(utcMillis(2026, 1, 15), utc))
        assertTrue(dayOnly.matchesTimestamp(utcMillis(2024, 9, 15), utc))
        assertFalse(dayOnly.matchesTimestamp(utcMillis(2026, 1, 16), utc))
    }

    @Test
    fun buildAvailableYearsShowsOnly2026In2026AndExpandsAutomaticallyWithSystemClock() {
        // In 2026, only 2026 box exists (no legacy 2022..2025 boxes)
        assertEquals(
            listOf(2026),
            HistoryDateFilter.buildAvailableYears(currentSystemYear = 2026)
        )
        // As the phone's system clock advances, future years are created automatically
        assertEquals(
            listOf(2027, 2026),
            HistoryDateFilter.buildAvailableYears(currentSystemYear = 2027)
        )
        assertEquals(
            listOf(2028, 2027, 2026),
            HistoryDateFilter.buildAvailableYears(currentSystemYear = 2028)
        )
        assertEquals(
            listOf(2030, 2029, 2028, 2027, 2026),
            HistoryDateFilter.buildAvailableYears(currentSystemYear = 2030)
        )
        // Pre-2026 timestamps do not pollute the year selector with pre-launch years
        assertEquals(
            listOf(2026),
            HistoryDateFilter.buildAvailableYears(
                currentSystemYear = 2026,
                entryYears = listOf(2024, 2025, 2026)
            )
        )
    }

    @Test
    fun maxDaysInMonthHandles30And31DayMonthsAndLeapYearFebruaryAccurately() {
        // All 12 months in 2026 (non-leap year -> Feb has 28 days)
        val expected2026 = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        for (month in 1..12) {
            assertEquals(
                "Month $month in 2026",
                expected2026[month - 1],
                HistoryDateFilter.maxDaysInMonth(year = 2026, month = month, currentSystemYear = 2026)
            )
        }
        // Leap years vs non-leap years for February
        assertEquals(28, HistoryDateFilter.maxDaysInMonth(year = 2026, month = 2, currentSystemYear = 2026))
        assertEquals(28, HistoryDateFilter.maxDaysInMonth(year = 2027, month = 2, currentSystemYear = 2026))
        assertEquals(29, HistoryDateFilter.maxDaysInMonth(year = 2028, month = 2, currentSystemYear = 2026))
        assertEquals(28, HistoryDateFilter.maxDaysInMonth(year = 2029, month = 2, currentSystemYear = 2026))
        assertEquals(28, HistoryDateFilter.maxDaysInMonth(year = 2100, month = 2, currentSystemYear = 2026))
        assertEquals(29, HistoryDateFilter.maxDaysInMonth(year = 2400, month = 2, currentSystemYear = 2026))

        // When year is null ("Any"), February respects the device's current system year
        assertEquals(28, HistoryDateFilter.maxDaysInMonth(year = null, month = 2, currentSystemYear = 2026))
        assertEquals(29, HistoryDateFilter.maxDaysInMonth(year = null, month = 2, currentSystemYear = 2028))

        // When month is null, default is 31 days
        assertEquals(31, HistoryDateFilter.maxDaysInMonth(year = 2026, month = null, currentSystemYear = 2026))
    }

    @Test
    fun contiguousMillisRangeProducesExactHalfOpenBoundsOrNullForNonContiguousFilters() {
        // Year-only range
        val yearRange = HistoryDateFilter(year = 2026).toContiguousMillisRange(utc)!!
        assertEquals(utcMillis(2026, 1, 1, hour = 0) - 30 * 60_000L, yearRange.first)
        assertEquals(utcMillis(2027, 1, 1, hour = 0) - 30 * 60_000L, yearRange.second)

        // Year + Month range (leap February 2028 -> 29 days)
        val febLeapRange = HistoryDateFilter(year = 2028, month = 2).toContiguousMillisRange(utc)!!
        assertEquals(29L * 24L * 60L * 60L * 1000L, febLeapRange.second - febLeapRange.first)

        // Exact day range -> exactly 24 hours in UTC
        val dayRange = HistoryDateFilter(year = 2026, month = 12, day = 12).toContiguousMillisRange(utc)!!
        assertEquals(24L * 60L * 60L * 1000L, dayRange.second - dayRange.first)
        assertTrue(utcMillis(2026, 12, 12, hour = 0) in dayRange.first until dayRange.second)
        assertFalse(utcMillis(2026, 12, 13, hour = 0) in dayRange.first until dayRange.second)

        // Non-contiguous filters return null so caller falls back to calendar matching
        assertEquals(null, HistoryDateFilter().toContiguousMillisRange(utc))
        assertEquals(null, HistoryDateFilter(month = 12).toContiguousMillisRange(utc))
        assertEquals(null, HistoryDateFilter(day = 15).toContiguousMillisRange(utc))
        assertEquals(null, HistoryDateFilter(year = 2026, day = 15).toContiguousMillisRange(utc))
    }

    @Test
    fun matchesDeletedEntryMatchesEitherCreatedOrDeletedTimestamp() {
        val cal = Calendar.getInstance(utc)
        val createdMay10 = utcMillis(2026, 5, 10)
        val deletedJun03 = utcMillis(2026, 6, 3)

        assertTrue(
            HistoryDateFilter(year = 2026, month = 5, day = 10)
                .matchesDeletedEntry(createdMay10, deletedJun03, cal)
        )
        assertTrue(
            HistoryDateFilter(year = 2026, month = 6, day = 3)
                .matchesDeletedEntry(createdMay10, deletedJun03, cal)
        )
        assertFalse(
            HistoryDateFilter(year = 2026, month = 7, day = 1)
                .matchesDeletedEntry(createdMay10, deletedJun03, cal)
        )
    }
}
