package com.kabirinvents.kabirlauncher

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeModeRulesTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test fun nextOccurrenceUsesLocalWeekdayAndTimeAndIsStrictlyFuture() {
        val mondayMorning = at(2026, Calendar.FEBRUARY, 2, 8, 59, utc)
        val rule = schedule("study", Calendar.MONDAY, 9 * 60)

        val next = HomeModeRules.nextOccurrence(listOf(rule), mondayMorning, utc)!!
        val local = Calendar.getInstance(utc).apply { timeInMillis = next.atMillis }
        assertEquals(Calendar.MONDAY, local.get(Calendar.DAY_OF_WEEK))
        assertEquals(9, local.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, local.get(Calendar.MINUTE))

        val exactlyAtRule = at(2026, Calendar.FEBRUARY, 2, 9, 0, utc)
        val followingWeek = HomeModeRules.nextOccurrence(listOf(rule), exactlyAtRule, utc)!!
        val futureLocal = Calendar.getInstance(utc).apply { timeInMillis = followingWeek.atMillis }
        assertEquals(Calendar.MONDAY, futureLocal.get(Calendar.DAY_OF_WEEK))
        assertEquals(9, futureLocal.get(Calendar.HOUR_OF_DAY))
        assertEquals(9, futureLocal.get(Calendar.DAY_OF_MONTH))
    }

    @Test fun nextOccurrenceUsesTheSuppliedLocalTimezone() {
        val malaysia = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
        val now = at(2026, Calendar.FEBRUARY, 2, 8, 30, malaysia)
        val rule = schedule("study", Calendar.MONDAY, 9 * 60)

        val next = HomeModeRules.nextOccurrence(listOf(rule), now, malaysia)!!
        val local = Calendar.getInstance(malaysia).apply { timeInMillis = next.atMillis }
        assertEquals(Calendar.MONDAY, local.get(Calendar.DAY_OF_WEEK))
        assertEquals(9, local.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, local.get(Calendar.MINUTE))
    }

    @Test fun latestDuePicksNewestMissedRuleAndHonorsLastProcessedTime() {
        val monday = schedule("study", Calendar.MONDAY, 9 * 60)
        val tuesday = schedule("chill", Calendar.TUESDAY, 12 * 60)
        val afterTuesdayNoon = at(2026, Calendar.FEBRUARY, 3, 12, 1, utc)
        val now = at(2026, Calendar.FEBRUARY, 4, 13, 0, utc)

        val due = HomeModeRules.latestDueOccurrence(listOf(monday, tuesday), now, afterTuesdayNoon, utc)
        assertNull(due)

        val beforeTuesdayNoon = at(2026, Calendar.FEBRUARY, 3, 11, 59, utc)
        val latest = HomeModeRules.latestDueOccurrence(listOf(monday, tuesday), now, beforeTuesdayNoon, utc)!!
        assertEquals("chill", latest.schedule.modeId)
        val local = Calendar.getInstance(utc).apply { timeInMillis = latest.atMillis }
        assertEquals(Calendar.TUESDAY, local.get(Calendar.DAY_OF_WEEK))
        assertEquals(12, local.get(Calendar.HOUR_OF_DAY))
    }

    @Test fun scheduleConflictsOnlyWhenDaysAndLocalTimesOverlap() {
        val mondayMorning = schedule("study", Calendar.MONDAY, 8 * 60)
        val mondayEvening = schedule("chill", Calendar.MONDAY, 19 * 60)
        val tuesdayMorning = schedule("work", Calendar.TUESDAY, 8 * 60)

        assertTrue(HomeModeRules.scheduleError(mondayMorning, listOf(mondayEvening), setOf("study", "chill")) == null)
        assertTrue(HomeModeRules.scheduleError(mondayMorning, listOf(tuesdayMorning), setOf("study", "work")) == null)
        assertEquals(
            "Another mode is already scheduled for one of those days at that time.",
            HomeModeRules.scheduleError(mondayMorning, listOf(schedule("weekend", Calendar.MONDAY, 8 * 60)), setOf("study", "weekend"))
        )
        assertEquals("Choose a home mode for this schedule.", HomeModeRules.scheduleError(mondayMorning, emptyList(), setOf("chill")))
        val noDays = ModeSchedule("no-days", "study", emptySet(), 8 * 60)
        assertFalse(HomeModeRules.scheduleError(noDays, emptyList(), setOf("study")) == null)
    }

    @Test fun profileAndScheduleSerializationKeepsModeRulesBoundedAndIndependent() {
        val modes = (0 until HomeModeRepository.MAX_MODES + 2).map { HomeMode("mode-$it", "Mode $it", "{}") }
        val decodedModes = HomeModeRules.decodeModes(HomeModeRules.encodeModes(modes))
        assertEquals(HomeModeRepository.MAX_MODES, decodedModes.size)
        assertEquals(modes.take(HomeModeRepository.MAX_MODES), decodedModes)

        val schedules = listOf(schedule("study", Calendar.MONDAY, 8 * 60), schedule("chill", Calendar.SATURDAY, 21 * 60))
        assertEquals(schedules, HomeModeRules.decodeSchedules(HomeModeRules.encodeSchedules(schedules)))
    }

    private fun schedule(modeId: String, day: Int, minute: Int) = ModeSchedule(
        id = "$modeId-$day-$minute",
        modeId = modeId,
        daysOfWeek = setOf(day),
        minuteOfDay = minute
    )

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int, zone: TimeZone): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis
}
