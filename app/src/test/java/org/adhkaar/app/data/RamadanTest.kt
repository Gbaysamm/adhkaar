package org.adhkaar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class RamadanTest {
    private val fajr = LocalTime.of(5, 20)
    private val maghrib = LocalTime.of(18, 40)
    private fun today(day: Int, month: Int, at: LocalTime, nextDay: Int = day + 1, nextMonth: Int = month) =
        Ramadan.today(HijriDay(day, month, 1448), HijriDay(nextDay, nextMonth, 1448), at, fajr, maghrib, exact = true)

    @Test
    fun phasesOfTheFastingDay() {
        assertEquals(Ramadan.Phase.SUHOOR, today(12, 9, LocalTime.of(4, 30))!!.phase)
        assertEquals(Ramadan.Phase.FASTING, today(12, 9, LocalTime.of(13, 0))!!.phase)
        assertEquals(Ramadan.Phase.IFTAR, today(12, 9, LocalTime.of(18, 30))!!.phase)
        assertEquals(Ramadan.Phase.IFTAR, today(12, 9, LocalTime.of(19, 10))!!.phase)
        assertEquals(Ramadan.Phase.NIGHT, today(12, 9, LocalTime.of(21, 0))!!.phase)
        assertEquals(12, today(12, 9, LocalTime.of(13, 0))!!.day)
    }

    @Test
    fun outsideRamadanNothing() {
        assertNull(today(12, 8, LocalTime.of(13, 0)))
        assertNull(today(1, 10, LocalTime.of(13, 0), nextDay = 2))
    }

    @Test
    fun theEveIsTheNightBeforeTheFirstFast() {
        val eve = today(29, 8, LocalTime.of(20, 0), nextDay = 1, nextMonth = 9)!!
        assertEquals(Ramadan.Phase.EVE, eve.phase)
        assertEquals(0, eve.day)
        // Not before Maghrib.
        assertNull(today(29, 8, LocalTime.of(15, 0), nextDay = 1, nextMonth = 9))
    }

    @Test
    fun theNightBelongsToTheDayAfter() {
        // The evening of the 20th is the 21st night, the first of the last ten, an odd one.
        val n = today(20, 9, LocalTime.of(22, 0))!!
        assertEquals(21, n.night)
        assertTrue(n.oddNight)
        assertTrue(n.lastTen)
        // Before Fajr on the 22nd, still the 22nd night (even).
        assertEquals(22, today(22, 9, LocalTime.of(3, 0))!!.night)
        // By day, no night; the 19th's evening is the 20th night, not yet the last ten.
        assertNull(today(25, 9, LocalTime.of(13, 0))!!.night)
        assertNull(today(19, 9, LocalTime.of(22, 0))!!.night)
        // After the last fast, the night is Eid's: no night of Ramadan.
        assertNull(today(30, 9, LocalTime.of(22, 0), nextDay = 1, nextMonth = 10)!!.night)
    }

    @Test
    fun notesComeInTurn() {
        val first = LocalDate.of(2027, 2, 8)
        val isFast = { d: LocalDate -> !d.isBefore(first) }
        val times = { _: LocalDate -> fajr to maghrib }
        // On the eve, the first suhoor.
        val eve = Ramadan.nextNote(first.minusDays(1).atTime(20, 0), isFast, times)!!
        assertEquals(Ramadan.Note.SUHOOR to first.atTime(4, 40), eve)
        // After suhoor's note, the iftar dua at Maghrib; after that, tomorrow's suhoor.
        assertEquals(Ramadan.Note.IFTAR to first.atTime(18, 40), Ramadan.nextNote(first.atTime(5, 0), isFast, times))
        assertEquals(Ramadan.Note.SUHOOR to first.plusDays(1).atTime(4, 40), Ramadan.nextNote(first.atTime(19, 0), isFast, times))
        // Long before Ramadan, nothing.
        assertNull(Ramadan.nextNote(LocalDateTime.of(2027, 1, 1, 12, 0), isFast, times))
    }

    @Test
    fun theLastTenNightsHaveANoteAfterIsha() {
        val first = LocalDate.of(2027, 2, 8)
        val isFast = { d: LocalDate -> !d.isBefore(first) && d.isBefore(first.plusDays(30)) }
        val times = { _: LocalDate -> fajr to maghrib }
        // The evening of the 20th fast begins the 21st night.
        val nightAfter = { d: LocalDate -> (java.time.temporal.ChronoUnit.DAYS.between(first, d).toInt() + 2).takeIf { it in 21..30 } }
        val isha = { _: LocalDate -> LocalTime.of(20, 0) }
        val day20 = first.plusDays(19)
        // After the iftar dua on the 20th, the night's note half an hour after Isha, then suhoor.
        assertEquals(Ramadan.Note.NIGHT to day20.atTime(20, 30), Ramadan.nextNote(day20.atTime(19, 0), isFast, times, nightAfter, isha))
        assertEquals(Ramadan.Note.SUHOOR to day20.plusDays(1).atTime(4, 40), Ramadan.nextNote(day20.atTime(20, 31), isFast, times, nightAfter, isha))
        // Before the last ten, no night note.
        val day10 = first.plusDays(9)
        assertEquals(Ramadan.Note.SUHOOR to day10.plusDays(1).atTime(4, 40), Ramadan.nextNote(day10.atTime(19, 0), isFast, times, nightAfter, isha))
        assertEquals(21, Ramadan.nightAfter(HijriDay(21, 9, 1448)))
        assertNull(Ramadan.nightAfter(HijriDay(20, 9, 1448)))
        assertNull(Ramadan.nightAfter(HijriDay(1, 10, 1448)))
    }
}
