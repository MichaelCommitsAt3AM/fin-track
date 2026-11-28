package com.fintrack.app.core.domain.util

import com.fintrack.app.core.domain.model.RecurrenceFrequency
import com.fintrack.app.core.domain.model.RecurringTransaction
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/** When a recurring transaction is due, and the stable ID each generated entry gets. */
object RecurrenceSchedule {

    /** Safety cap: never create more than this many entries for one rule in one run. */
    const val MAX_PER_RUN = 400

    /**
     * Occurrence times (epoch millis) of a rule that fall in (`after`, `now`].
     *
     * Occurrence n is `startDate + n periods`, always counted from the start date, so a monthly
     * rule started on 31 Jan lands on 28/29 Feb and then back on 31 Mar (no drift).
     * Occurrence 0 is the start date itself.
     */
    fun dueOccurrences(
        startDate: Long,
        frequency: RecurrenceFrequency,
        after: Long,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Long> {
        if (startDate > now) return emptyList()
        val start = LocalDateTime.ofInstant(Instant.ofEpochMilli(startDate), zone)
        val result = ArrayList<Long>()
        var n = 0L
        while (result.size < MAX_PER_RUN) {
            val occurrence = when (frequency) {
                RecurrenceFrequency.DAILY -> start.plusDays(n)
                RecurrenceFrequency.WEEKLY -> start.plusWeeks(n)
                RecurrenceFrequency.MONTHLY -> start.plusMonths(n)
                RecurrenceFrequency.YEARLY -> start.plusYears(n)
            }.atZone(zone).toInstant().toEpochMilli()
            if (occurrence > now) break
            if (occurrence > after) result.add(occurrence)
            n++
        }
        return result
    }

    /**
     * Transaction ID for one occurrence. Built from the rule's content (not its local row ID,
     * which differs between phones), so two synced phones that both generate the same
     * occurrence write the same transaction instead of a duplicate.
     */
    fun occurrenceId(rule: RecurringTransaction, occurrence: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val key = "${rule.type.name}|${rule.category}|${rule.frequency.name}|${rule.startDate}"
        val ruleKey = UUID.nameUUIDFromBytes(key.toByteArray()).toString().replace("-", "").take(16)
        val day = Instant.ofEpochMilli(occurrence).atZone(zone).toLocalDate().toEpochDay()
        return "rec_${ruleKey}_$day"
    }
}
