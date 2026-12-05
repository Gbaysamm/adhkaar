package org.adhkaar.app.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class QuranReminderTimesTest {
    private val zone = ZoneId.of("Africa/Lagos")
    private fun at(d: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, zone)
    private fun day(d: Int) = LocalDate.of(2026, 12, d)

    @Test
    fun `a random time stays in the window, every day`() {
        repeat(400) { i ->
            val m = QuranReminderTimes.randomMinute(day(1).plusDays(i.toLong()), 9 * 60, 21 * 60)
            assertTrue("$m", m in 9 * 60..21 * 60)
        }
    }

    @Test
    fun `the random time changes from day to day but not within a day`() {
        val picks = (0L until 30L).map { QuranReminderTimes.randomMinute(day(1).plusDays(it), 9 * 60, 21 * 60) }
        assertTrue(picks.distinct().size > 20)
        assertEquals(QuranReminderTimes.randomMinute(day(5), 540, 1260), QuranReminderTimes.randomMinute(day(5), 540, 1260))
    }

    @Test
    fun `a window past midnight wraps, and an empty one is its start`() {
        repeat(200) { i ->
            val m = QuranReminderTimes.randomMinute(day(1).plusDays(i.toLong()), 22 * 60, 2 * 60)
            assertTrue("$m", m in 22 * 60..26 * 60)
        }
        assertEquals(600, QuranReminderTimes.randomMinute(day(1), 600, 600))
    }

    @Test
    fun `next is today's time if still to come, else tomorrow's`() {
        assertEquals(day(5) to at(5, 6, 15), QuranReminderTimes.next(at(5, 5, 0), null) { 6 * 60 + 15 })
        assertEquals(day(6) to at(6, 6, 15), QuranReminderTimes.next(at(5, 7, 0), null) { 6 * 60 + 15 })
    }

    @Test
    fun `a day already reminded is not reminded again, even if its time moved later`() {
        assertEquals(day(6) to at(6, 20, 0), QuranReminderTimes.next(at(5, 9, 0), lastShown = day(5)) { 20 * 60 })
    }

    @Test
    fun `last night's window can still fire after midnight`() {
        // Yesterday's 22:00–02:00 window picked 01:00 today.
        assertEquals(day(4) to at(5, 1, 0), QuranReminderTimes.next(at(5, 0, 30), null) { 25 * 60 })
    }

    @Test
    fun `al-Mulk follows Isha by 30 minutes unless a time is set`() {
        assertEquals(20 * 60 + 20, QuranReminderTimes.mulkMinute(-1, 19 * 60 + 50))
        assertEquals(15, QuranReminderTimes.mulkMinute(-1, 23 * 60 + 45))
        assertEquals(22 * 60, QuranReminderTimes.mulkMinute(22 * 60, 19 * 60 + 50))
    }

    @Test
    fun `the reminder is quiet once today's target is met`() {
        assertEquals(3, QuranReminderTimes.pagesLeft(5, 2))
        assertEquals(0, QuranReminderTimes.pagesLeft(5, 5))
        assertEquals(0, QuranReminderTimes.pagesLeft(5, 9))
    }

    @Test
    fun `al-Mulk counts as read only when all its pages were read that day`() {
        val pages = QuranReminderTimes.MULK_PAGES
        val all = pages.map { "${day(5)}|$it" }.toSet()
        assertTrue(QuranReminderTimes.allRead(all, day(5), pages))
        assertFalse(QuranReminderTimes.allRead(all - "${day(5)}|563", day(5), pages))
        assertFalse(QuranReminderTimes.allRead(all, day(6), pages))
    }

    @Test
    fun `al-Mulk's pages match the mushaf`() {
        // mushaf.txt: "P562" starts a page, "H67" is al-Mulk's heading, "H68" al-Qalam's.
        var page = 0
        val headings = mutableMapOf<Int, Int>()
        File("src/main/assets/quran/mushaf.txt").forEachLine { line ->
            if (line.startsWith("P")) page = line.substring(1).toInt()
            if (line.startsWith("H")) headings[line.substring(1).toInt()] = page
        }
        assertEquals(headings[67], QuranReminderTimes.MULK_PAGES.first)
        assertEquals(headings[68], QuranReminderTimes.MULK_PAGES.last)
    }
}
