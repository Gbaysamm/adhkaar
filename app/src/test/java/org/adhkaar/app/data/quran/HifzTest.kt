package org.adhkaar.app.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HifzTest {
    private val today = LocalDate.of(2027, 1, 10)

    @Test
    fun aSurahIsLearnedAyahByAyahThenComesBackTomorrow() {
        // Al-Ikhlas: four ayahs.
        var s = Hifz.start(112, known = false, today)
        repeat(3) { s = Hifz.learned(s, today) }
        assertFalse(s.done)
        assertEquals(3, s.learned)
        s = Hifz.learned(s, today)
        assertTrue(s.done)
        assertEquals(today.plusDays(1), s.due)
        assertEquals(s, Hifz.learned(s, today))
    }

    @Test
    fun heldItGoesFurtherApartSlipsBringItSoonerForgottenStartsAgain() {
        var s = Hifz.start(112, known = false, today).let { var x = it; repeat(4) { x = Hifz.learned(x, today) }; x }
        val day = today.plusDays(1)
        s = Hifz.reviewed(s, Hifz.Recall.STRONG, day)
        assertEquals(1, s.stage)
        assertEquals(day.plusDays(3), s.due)
        s = Hifz.reviewed(s, Hifz.Recall.STRONG, day)
        assertEquals(day.plusDays(7), s.due)
        s = Hifz.reviewed(s, Hifz.Recall.SLIPS, day)
        assertEquals(1, s.stage)
        assertEquals(day.plusDays(1), s.due)
        s = Hifz.reviewed(s, Hifz.Recall.FORGOT, day)
        assertEquals(0, s.stage)
        assertEquals(1, s.lapses)
        assertEquals(4, s.reviews)
        // Memorised stays memorised.
        assertTrue(s.done)
    }

    @Test
    fun aKnownSurahGoesStraightToReview() {
        val s = Hifz.start(1, known = true, today)
        assertTrue(s.done)
        assertEquals(today.plusDays(3), s.due)
        assertEquals(listOf(s), Hifz.due(listOf(s), today.plusDays(3)))
        assertEquals(emptyList<HifzSurah>(), Hifz.due(listOf(s), today.plusDays(2)))
    }

    @Test
    fun strengthFadesWhenAReviewIsLeft() {
        val s = Hifz.start(1, known = true, today)
        val onTime = Hifz.strength(s, today.plusDays(3))
        val late = Hifz.strength(s, today.plusDays(9))
        assertTrue(late < onTime)
        assertEquals(0f, Hifz.strength(Hifz.start(1, false, today), today))
    }

    @Test
    fun encodesAndDecodes() {
        val s = Hifz.reviewed(Hifz.start(114, known = true, today), Hifz.Recall.SLIPS, today)
        assertEquals(s, HifzSurah.decode(s.encode()))
        assertNull(HifzSurah.decode("rubbish"))
    }

    @Test
    fun learningHidesHalfThenAll() {
        assertEquals(setOf(1, 3), Hifz.hidden(5, Hifz.Step.HALF))
        assertEquals(5, Hifz.hidden(5, Hifz.Step.BLANK).size)
        assertTrue(Hifz.hidden(5, Hifz.Step.READ).isEmpty())
    }

    private fun held(surah: Int, on: LocalDate = today) = Hifz.start(surah, known = true, on)

    @Test
    fun recitedInAPrayerCountsAsAHeldReviewOnlyWhenOneHasCome() {
        val s = held(112) // due in three days
        val early = Hifz.prayed(s, today)
        assertEquals(1, early.prayers)
        assertEquals(s.due, early.due)
        assertEquals(0, early.reviews)
        assertEquals(early, Hifz.prayed(early, today)) // once a day
        val onTime = Hifz.prayed(early, s.due!!)
        assertEquals(2, onTime.prayers)
        assertEquals(1, onTime.reviews)
        assertEquals(1, onTime.held)
        assertEquals(s.stage + 1, onTime.stage)
    }

    @Test
    fun prayerSuggestionsLeaveOutWhatIsDueAndAlFatihahLongestSincePrayedFirst() {
        val all = listOf(held(1, today.minusDays(10)), Hifz.prayed(held(112), today.minusDays(1)), held(113, today.minusDays(5)), held(114), held(111))
        // 113 is due (started five days ago, due after three): it is in the review list instead.
        val picks = Hifz.forPrayer(all, today)
        assertEquals(listOf(114, 111), picks)
        assertFalse(1 in picks)
        assertFalse(113 in picks)
    }

    @Test
    fun aGoalShowsItsProgressNextSurahPaceAndReportWhenReached() {
        val goal = HifzGoal(Hifz.Target.LAST_TEN, today, by = today.plusDays(9))
        val total = Hifz.Target.LAST_TEN.ayahs
        assertEquals(0 to 0, Hifz.progress(goal, emptyList()))
        assertEquals(114, Hifz.nextFor(goal, emptyList()))
        assertEquals((total + 9) / 10, Hifz.pace(goal, emptyList(), today))
        val learning = Hifz.learned(Hifz.start(113, false, today), today)
        assertEquals(113, Hifz.nextFor(goal, listOf(held(114), learning)))
        assertEquals(6 + 1 to 1, Hifz.progress(goal, listOf(held(114), learning)))
        assertNull(Hifz.report(goal, listOf(held(114))))
        val finish = today.plusDays(20)
        val all = (105..114).map { held(it, if (it == 105) finish else today) }
        val report = Hifz.report(goal, all)!!
        assertEquals(finish, report.finished)
        assertEquals(21, report.days)
        assertEquals(10, report.surahs)
        assertEquals(total, report.ayahs)
        assertEquals(report, HifzReport.decode(report.encode()))
        assertEquals(goal, HifzGoal.decode(goal.encode()))
    }

    @Test
    fun anOlderRecordStillReads() {
        val old = "112|4|2027-01-01|2027-01-02|1|2027-01-05||0|0"
        val s = HifzSurah.decode(old)!!
        assertEquals(0, s.prayers)
        assertNull(s.prayed)
        assertEquals(s, HifzSurah.decode(s.encode()))
    }
}
