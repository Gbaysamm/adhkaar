package org.adhkaar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class RecapTest {
    private val zone = ZoneId.of("UTC")
    private val friday = LocalDate.of(2026, 12, 11)
    private val ready = { d: LocalDate -> d.atTime(14, 0).atZone(zone) }

    @Test
    fun theWeekTurnsOverAfterJumuah() {
        // Friday morning still shows last week's; after Jumu'ah, this week's.
        assertEquals(friday.minusWeeks(1), Recap.friday(friday.atTime(10, 0).atZone(zone), ready))
        assertEquals(friday, Recap.friday(friday.atTime(15, 0).atZone(zone), ready))
        // Thursday shows the one told last Friday.
        assertEquals(friday.minusWeeks(1), Recap.friday(friday.minusDays(1).atTime(20, 0).atZone(zone), ready))
        assertEquals(friday, Recap.friday(ZonedDateTime.of(friday.plusDays(6).atTime(23, 0), zone), ready))
    }

    @Test
    fun theWeekIsToldFromWhatWasKept() {
        val start = friday.minusDays(7)
        val days = (0L..13L).associate { i ->
            val d = start.minusDays(7).plusDays(i)
            // Last week: 3 kept. This week: all but Tuesday (graced) and Wednesday (missed).
            d to when {
                d.isBefore(start) -> if (i < 3) Habit.Day.KEPT else Habit.Day.MISSED
                d.dayOfWeek == java.time.DayOfWeek.TUESDAY -> Habit.Day.GRACED
                d.dayOfWeek == java.time.DayOfWeek.WEDNESDAY -> Habit.Day.MISSED
                else -> Habit.Day.KEPT
            }
        }
        val week = (0L..6L).map { start.plusDays(it) }
        val history = week.filter { days[it] == Habit.Day.KEPT }.map { Streaks.key(it, SessionType.MORNING) }.toSet() +
            Streaks.key(start, SessionType.EVENING)
        val records = listOf(
            SessionRecord(start, SessionType.MORNING, startMinute = 400, endMinute = 410, done = 12, total = 21, stoppedAt = "kursi", skipped = setOf("x")),
            SessionRecord(start.plusDays(1), SessionType.MORNING, startMinute = 405, endMinute = 413, done = 12, total = 21, stoppedAt = "kursi"),
        )
        val times = week.map { "$it|morning|${400 + it.dayOfMonth % 3}" }.toSet()
        val log = setOf("$start|1", "$start|2", "${start.plusDays(2)}|3", "${start.minusDays(3)}|9")
        val recap = Recap.build(
            friday, days, firstDay = start.minusDays(30), history = history, times = times, records = records,
            extras = { d, t -> if (d == start && t == SessionType.MORNING) 3 else 0 },
            setSize = { 10 }, quranLog = log, streak = 9,
        )
        assertEquals(5, recap.kept)
        assertEquals(3, recap.lastKept)
        assertEquals(5, recap.morning)
        assertEquals(1, recap.evening)
        // Recorded sets say 12 (one with 3 more after it); the rest count the set's size.
        assertEquals(12 + 3 + 12 + 3 * 10 + 10, recap.adhkaar)
        assertEquals(18, recap.minutes)
        assertEquals(3, recap.pages)
        assertEquals(1, recap.lastPages)
        assertEquals("kursi", recap.held)
        assertEquals(2, recap.heldTimes)
        assertTrue(recap.usualMorning in 400..402)
        assertNull(recap.usualEvening)
        assertEquals(14, recap.next)
        assertEquals(Habit.Day.GRACED, recap.days[4])
    }

    @Test
    fun alKahfIsCountedOnFridaysReadInFull() {
        val start = friday.minusDays(7)
        val kahf = org.adhkaar.app.schedule.QuranReminderTimes.KAHF_PAGES
        // Read in full on the week's Friday; part of it on the Thursday doesn't count.
        val log = kahf.map { "$start|$it" }.toSet() + "${start.plusDays(6)}|293"
        val recap = Recap.build(
            friday, emptyMap(), firstDay = start.minusDays(30), history = emptySet(), times = emptySet(), records = emptyList(),
            extras = { _, _ -> 0 }, setSize = { 10 }, quranLog = log, streak = 0,
        )
        assertEquals(listOf(true), recap.kahf)
        assertEquals(1, recap.kahfRead)
        val partly = Recap.build(
            friday, emptyMap(), firstDay = start.minusDays(30), history = emptySet(), times = emptySet(), records = emptyList(),
            extras = { _, _ -> 0 }, setSize = { 10 }, quranLog = log - "$start|300", streak = 0,
        )
        assertEquals(0, partly.kahfRead)
    }

    @Test
    fun aWeekBeforeTheAppIsntCompared() {
        val recap = Recap.build(
            friday, emptyMap(), firstDay = friday.minusDays(3), history = emptySet(), times = emptySet(), records = emptyList(),
            extras = { _, _ -> 0 }, setSize = { 10 }, quranLog = emptySet(), streak = 0,
        )
        assertNull(recap.lastKept)
        assertNull(recap.days[0])
        assertTrue(recap.empty)
    }

    // A plain calendar standing in for the Hijri one: months of 30 days from 1 Jan 2027, twelve to a year.
    private val origin = LocalDate.of(2027, 1, 1)
    private val hijri = { d: LocalDate ->
        val n = java.time.temporal.ChronoUnit.DAYS.between(origin, d).toInt()
        val m = Math.floorDiv(n, 30)
        HijriDay(Math.floorMod(n, 30) + 1, Math.floorMod(m, 12) + 1, 1448 + Math.floorDiv(m, 12))
    }

    @Test
    fun aMonthIsToldOnTheFirstMorningOfTheNext() {
        val second = origin.plusDays(30)
        // Early on the 1st, the month before last is still the one told.
        assertEquals(origin.minusDays(30)..origin.minusDays(1), Recap.lastMonth(second.atTime(7, 0).atZone(zone), hijri))
        assertEquals(origin..origin.plusDays(29), Recap.lastMonth(second.atTime(10, 0).atZone(zone), hijri))
        assertEquals(origin..origin.plusDays(29), Recap.lastMonth(second.plusDays(20).atTime(10, 0).atZone(zone), hijri))
    }

    @Test
    fun aYearIsToldThroughMuharram() {
        val newYear = origin.plusDays(360)
        assertEquals(origin..newYear.minusDays(1), Recap.lastYear(newYear.atTime(10, 0).atZone(zone), hijri))
        assertEquals(origin..newYear.minusDays(1), Recap.lastYear(newYear.plusDays(29).atTime(10, 0).atZone(zone), hijri))
        // Safar: the year has had its month.
        assertNull(Recap.lastYear(newYear.plusDays(30).atTime(10, 0).atZone(zone), hijri))
    }

    @Test
    fun aMonthShowsHowItWentOverTime() {
        val days = (0L..29L).map { origin.plusDays(it) }
        // Kept more as the month went on: weeks of 2, 4, 6, 7 days and 2 of 2.
        val keptDays = days.filterIndexed { i, _ -> val w = i / 7; val d = i % 7; d < listOf(2, 4, 6, 7, 2)[w] }.toSet()
        val recap = Recap.build(
            RecapKind.MONTH, days, emptyList(), days.chunked(7).mapIndexed { i, ds -> Triple(i + 1, ds, false) },
            days = days.associateWith { if (it in keptDays) Habit.Day.KEPT else Habit.Day.MISSED },
            firstDay = origin.minusDays(100), history = emptySet(), times = emptySet(), records = emptyList(),
            extras = { _, _ -> 0 }, setSize = { 10 }, quranLog = emptySet(), streak = 9, hijri = hijri(origin),
        )
        assertEquals(listOf(2, 4, 6, 7, 2), recap.buckets.map { it.kept })
        assertTrue(recap.buckets.last().rate > recap.buckets.first().rate)
        assertEquals(30, recap.length)
        assertEquals(1, recap.hijriMonth)
        // Week 4 whole, then two more at the start of week 5.
        assertEquals(9, recap.longest)
    }
}
