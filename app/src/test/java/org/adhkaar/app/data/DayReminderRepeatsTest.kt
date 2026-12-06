package org.adhkaar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.chrono.HijrahDate

/** The reminder of the day must not come round again soon, on ordinary days or on special ones. */
class DayReminderRepeatsTest {
    private val assets = File("src/main/assets")
    private val library = DayReminders.library(
        special = File(assets, "reminders.json").readText(),
        index = File(assets, "reminders/library.json").readText(),
    ) { File(assets, DayReminders.chunkPath(it)).readText() }
    private val all: List<DayReminder> = library.toList()

    private data class Shown(val date: LocalDate, val hijri: HijriDay, val reminder: DayReminder)

    private fun shown(from: LocalDate, days: Int, offset: Int = 0) = (0 until days).map {
        val date = from.plusDays(it.toLong())
        val hijri = IslamicCalendar.hijri(date, offset)
        Shown(date, hijri, DayReminders.forDate(library, date, hijri))
    }

    private fun hijriYear(year: Int, offset: Int = 0): List<Shown> {
        val start = LocalDate.from(HijrahDate.of(year, 1, 1)).minusDays(offset.toLong())
        return shown(start.minusDays(5), 365, offset).filter { it.hijri.year == year }
    }

    /** What the reader sees: two items with the same words are the same reminder to them. */
    private fun text(r: DayReminder) = r.meaning.lowercase().filter { it.isLetterOrDigit() }

    private fun repeats(days: List<Shown>) =
        days.groupBy { text(it.reminder) }.filterValues { it.size > 1 }.values.map { group -> group.map { "${it.date} ${it.reminder.id}" } }

    @Test
    fun `nothing repeats within a Hijri year`() {
        for (year in 1448..1453) for (offset in -1..1) {
            val days = hijriYear(year, offset)
            assertTrue("$year has ${days.size} days", days.size in 354..355)
            assertEquals("repeats in $year (offset $offset)", emptyList<List<String>>(), repeats(days))
        }
    }

    @Test
    fun `nothing repeats within a year of any start`() {
        // Ramadan 1448 falls in February and March 2027.
        val days = shown(LocalDate.of(2026, 12, 5), 3 * 365)
        val gaps = days.groupBy { text(it.reminder) }.values.flatMap { group ->
            group.zipWithNext { a, b -> b.date.toEpochDay() - a.date.toEpochDay() }
        }
        // An event's items keep their day of the event, so they come back a Hijri year later
        // (a Friday's, within a week of that).
        assertTrue("an item came back after ${gaps.minOrNull()} days", gaps.all { it >= 347 })
    }

    @Test
    fun `Ramadan never repeats and shows each of its items once`() {
        for (year in 1448..1453) {
            val ramadan = hijriYear(year).filter { it.hijri.month == 9 }
            assertTrue(ramadan.size in 29..30)
            assertEquals("repeats in Ramadan $year", emptyList<List<String>>(), repeats(ramadan))
            assertEquals(all.filter { it.event == EventKind.RAMADAN }.map { it.id }, ramadan.filter { it.reminder.event == EventKind.RAMADAN }.map { it.reminder.id })
            assertEquals(all.filter { it.event == EventKind.LAST_TEN_NIGHTS }.map { it.id }, ramadan.filter { it.reminder.event == EventKind.LAST_TEN_NIGHTS }.map { it.reminder.id })
        }
    }

    @Test
    fun `Ramadan days have a Ramadan item as far as the pool allows`() {
        val ramadanPool = all.count { it.event == EventKind.RAMADAN }
        val lastTenPool = all.count { it.event == EventKind.LAST_TEN_NIGHTS }
        for (year in 1448..1453) for (offset in -1..1) {
            val ramadan = hijriYear(year, offset).filter { it.hijri.month == 9 }
            val first20 = ramadan.filter { it.hijri.day <= 20 }
            val last10 = ramadan.filter { it.hijri.day > 20 }
            assertEquals("Ramadan $year days 1-20", minOf(ramadanPool, 20), first20.count { it.reminder.event == EventKind.RAMADAN })
            // The 30th, when the month has one, is the last of the ten slots.
            assertEquals("Ramadan $year last ten", minOf(lastTenPool, if (last10.size == 10) 10 else 9), last10.count { it.reminder.event == EventKind.LAST_TEN_NIGHTS })
            // A day between them shows an everyday item, or a Friday's.
            assertTrue(ramadan.all { it.reminder.event in setOf(null, EventKind.RAMADAN, EventKind.LAST_TEN_NIGHTS, EventKind.JUMUAH) })
        }
    }

    @Test
    fun `Fridays have a Friday item as far as the pool allows`() {
        val pool = all.filter { it.event == EventKind.JUMUAH }
        for (year in 1448..1453) {
            val fridays = hijriYear(year).filter { it.date.dayOfWeek == java.time.DayOfWeek.FRIDAY }
            val friday = fridays.filter { it.reminder.event == EventKind.JUMUAH }
            // A Friday that is also a rarer event's day (a white day, a day of Ramadan or of the
            // ten days) may show that event's item instead, and then that week's Friday item
            // waits for next year.
            val other = fridays.count { it.reminder.event != null && it.reminder.event != EventKind.JUMUAH }
            assertEquals(friday.map { it.reminder.id }.distinct(), friday.map { it.reminder.id })
            assertTrue("$year: ${friday.size} Friday items of ${pool.size}", friday.size >= minOf(pool.size, fridays.size) - other)
        }
    }

    @Test
    fun `event pools fit their days, so each item keeps its day`() {
        // A pool longer than its event's days moves round year by year (fine for a single day
        // like 'Arafah), which would move a dated item such as the hair-and-nails ruling.
        val days = mapOf(
            EventKind.JUMUAH to 51, EventKind.WHITE_DAYS to 32, EventKind.RAMADAN to 20,
            EventKind.LAST_TEN_NIGHTS to 10, EventKind.DHUL_HIJJAH_TEN to 8,
        )
        days.forEach { (kind, n) -> assertTrue("$kind has more items than days", all.count { it.event == kind } <= n) }
    }

    @Test
    fun `the hair-and-nails ruling falls on 1 Dhul Hijjah`() {
        for (year in 1448..1453) for (offset in -1..1) {
            val first = hijriYear(year, offset).single { it.hijri.month == 12 && it.hijri.day == 1 }
            assertEquals("$year (offset $offset)", "dhul_hijjah_sacrifice_hair_nails", first.reminder.id)
        }
    }

    @Test
    fun `every special-day item comes round`() {
        val seen = (1448..1453).flatMap { hijriYear(it) }.mapNotNull { it.reminder.event?.let { _ -> it.reminder.id } }.toSet()
        assertEquals(all.filter { it.event != null }.map { it.id }.toSet(), seen)
    }

    @Test
    fun `no two items carry the same text`() {
        val byText = all.groupBy { text(it) }.filterValues { it.size > 1 }
        assertEquals(emptyMap<String, List<String>>(), byText.mapValues { (_, v) -> v.map { it.id } })
        val arabic = all.filter { !it.arabic.isNullOrBlank() }
            // Bare letters: no vowel marks or verse markers, and alif wasla read as alif.
            .groupBy { r -> r.arabic!!.replace('ٱ', 'ا').filter { it in 'ء'..'ي' } }
            .filterValues { it.size > 1 }
        assertEquals(emptyMap<String, List<String>>(), arabic.mapValues { (_, v) -> v.map { it.id } })
    }

    @Test
    fun `no everyday hadith repeats a special-day one`() {
        // The special-day items are the app's own short wording of hadith that HadeethEnc also
        // translates; the same hadith in the everyday rotation would come round a second time.
        fun numbers(r: DayReminder) = Regex("""(Sahih al-Bukhari|Sahih Muslim) ([\d, ]+)""").findAll(r.reference)
            .flatMap { m -> Regex("""\d+""").findAll(m.groupValues[2]).map { "${m.groupValues[1]} ${it.value}" } }.toSet()
        val special = library.special.filter { it.kind != ReminderKind.VERSE }.associateWith { numbers(it) }
        val clashes = (0 until library.everydayCount).map { library.everyday(it) }.filter { it.kind == ReminderKind.HADITH }
            .flatMap { r -> special.filter { (_, n) -> n.intersect(numbers(r)).isNotEmpty() }.map { "${it.key.id} and ${r.id}" } }
        assertEquals(emptyList<String>(), clashes)
    }
}
