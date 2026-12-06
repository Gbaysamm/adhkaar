package org.adhkaar.app.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class SunnahSurahsTest {
    private val fajr = LocalTime.of(5, 20)
    private val maghrib = LocalTime.of(18, 45)
    private val isha = LocalTime.of(20, 0)
    private val mulkAt = LocalTime.of(20, 30)
    private val friday = LocalDate.of(2026, 12, 4)
    private val thursday = friday.minusDays(1)

    private fun due(at: LocalDateTime, log: Set<String> = emptySet()) = SunnahSurahs.due(at, fajr, maghrib, isha, mulkAt, log)
    private fun read(date: LocalDate, pages: IntRange) = pages.map { "$date|$it" }.toSet()

    @Test
    fun mulkFromIshaUntilFajr() {
        assertNull(due(thursday.atTime(19, 30)))
        assertEquals(SunnahSurahs.Due(SunnahSurahs.Kind.MULK, mulkAt), due(thursday.atTime(20, 10)))
        assertEquals(SunnahSurahs.Due(SunnahSurahs.Kind.MULK), due(thursday.atTime(22, 0)))
        assertEquals(SunnahSurahs.Due(SunnahSurahs.Kind.MULK), due(friday.atTime(1, 0)))
    }

    @Test
    fun mulkGoesOnceRead() {
        val log = read(thursday, SunnahSurahs.Kind.MULK.pages)
        assertNull(due(thursday.atTime(22, 0), log))
        // Read before midnight: still done after it.
        assertNull(due(friday.atTime(1, 0), log))
        // Not done the night before: back the next night.
        assertEquals(SunnahSurahs.Kind.MULK, due(friday.atTime(22, 0), log)?.kind)
    }

    @Test
    fun kahfOnFridayDaytime() {
        assertNull(due(thursday.atTime(12, 0)))
        assertEquals(SunnahSurahs.Kind.KAHF, due(friday.atTime(12, 0))?.kind)
        assertNull(due(friday.atTime(19, 0)))
        assertNull(due(friday.atTime(12, 0), read(friday, SunnahSurahs.Kind.KAHF.pages)))
    }
}
