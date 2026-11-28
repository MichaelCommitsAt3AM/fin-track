package com.fintrack.app.core.domain.util

import com.fintrack.app.core.domain.model.RecurrenceFrequency
import com.fintrack.app.core.domain.model.RecurringTransaction
import com.fintrack.app.core.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class RecurrenceScheduleTest {

    private val zone = ZoneId.of("Africa/Nairobi")
    private fun millis(y: Int, m: Int, d: Int, h: Int = 9) =
        LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()
    private fun dates(list: List<Long>) =
        list.map { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }

    @Test
    fun `monthly from 31 Jan clamps to month end without drifting`() {
        val start = millis(2026, 1, 31)
        val due = RecurrenceSchedule.dueOccurrences(
            start, RecurrenceFrequency.MONTHLY, after = start, now = millis(2026, 4, 30, 23), zone = zone
        )
        assertEquals(
            listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30)),
            dates(due)
        )
    }

    @Test
    fun `only occurrences after the last generated one and up to now`() {
        val start = millis(2026, 11, 1)
        val due = RecurrenceSchedule.dueOccurrences(
            start, RecurrenceFrequency.WEEKLY, after = millis(2026, 11, 8), now = millis(2026, 11, 22, 8), zone = zone
        )
        // 15 Nov is due; 22 Nov at 09:00 is still in the future at 08:00
        assertEquals(listOf(LocalDate.of(2026, 11, 15)), dates(due))
    }

    @Test
    fun `catches up every missed day`() {
        val start = millis(2026, 11, 1)
        val due = RecurrenceSchedule.dueOccurrences(
            start, RecurrenceFrequency.DAILY, after = start, now = millis(2026, 11, 5, 12), zone = zone
        )
        assertEquals(4, due.size) // 2, 3, 4, 5 Nov
    }

    @Test
    fun `future start date yields nothing`() {
        val due = RecurrenceSchedule.dueOccurrences(
            millis(2027, 1, 1), RecurrenceFrequency.DAILY, after = 0, now = millis(2026, 12, 1), zone = zone
        )
        assertTrue(due.isEmpty())
    }

    @Test
    fun `run is capped`() {
        val due = RecurrenceSchedule.dueOccurrences(
            millis(2020, 1, 1), RecurrenceFrequency.DAILY, after = 0, now = millis(2026, 1, 1), zone = zone
        )
        assertEquals(RecurrenceSchedule.MAX_PER_RUN, due.size)
    }

    @Test
    fun `occurrence id is stable for the same rule content and day, and differs by day`() {
        val rule = RecurringTransaction(
            id = 7, userId = "a", type = TransactionType.EXPENSE, amount = 100.0,
            category = "Rent", startDate = millis(2026, 1, 1), frequency = RecurrenceFrequency.MONTHLY, notes = null
        )
        val sameOnOtherPhone = rule.copy(id = 42, userId = "b")
        val occ = millis(2026, 2, 1)
        assertEquals(
            RecurrenceSchedule.occurrenceId(rule, occ, zone),
            RecurrenceSchedule.occurrenceId(sameOnOtherPhone, occ, zone)
        )
        assertNotEquals(
            RecurrenceSchedule.occurrenceId(rule, occ, zone),
            RecurrenceSchedule.occurrenceId(rule, millis(2026, 3, 1), zone)
        )
    }
}
