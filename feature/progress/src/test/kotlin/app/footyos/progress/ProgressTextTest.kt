package app.footyos.progress

import app.footyos.data.local.PerformanceTestEntity
import app.footyos.data.local.WeightEntity
import app.footyos.domain.CalorieAdvice
import app.footyos.domain.Limits
import app.footyos.domain.WeighIn
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTextTest {
    private val today = LocalDate.of(2026, 6, 10)

    @Test fun thePlannedLineNamesTheTargetAndTheDay() {
        assertEquals(
            "Planned to reach 67 kg around 22 September.",
            ProgressText.planned(88.6, 67.0, LocalDate.of(2026, 9, 22), today),
        )
        // Past the turn of the year, the year is part of the date.
        assertEquals(
            "Planned to reach 67.5 kg around 3 February 2027.",
            ProgressText.planned(88.6, 67.5, LocalDate.of(2027, 2, 3), today),
        )
    }

    @Test fun atTheTargetThereIsNoDateLeftToPlan() {
        assertEquals("You are at your target weight of 67 kg.", ProgressText.planned(67.0, 67.0, today, today))
        assertEquals("You are at your target weight of 67 kg.", ProgressText.planned(66.4, 67.0, today, today))
    }

    @Test fun theCalorieCheckSaysWhatItSuggests() {
        assertEquals("No change to your calories.", ProgressText.advice(CalorieAdvice(0.7, 0, null), today))
        assertEquals("Suggested: 100 kcal a day less.", ProgressText.advice(CalorieAdvice(0.3, -100, null), today))
        assertEquals("Suggested: 100 kcal a day more.", ProgressText.advice(CalorieAdvice(1.1, 100, null), today))
        assertEquals(
            "Your calories changed this week. The next check is from 14 June.",
            ProgressText.advice(CalorieAdvice(0.3, 0, LocalDate.of(2026, 6, 14)), today),
        )
    }

    @Test fun onlyWeighInsThatReadAndCanBeTrueAreDrawn() {
        val stored = listOf(
            WeightEntity("2026-06-08", 88.9),
            WeightEntity("2026-06-01", 89.4),
            // Older versions read "88,5" as 885.
            WeightEntity("2026-06-05", 885.0),
            WeightEntity("not a date", 88.0),
        )
        assertEquals(
            listOf(WeighIn(LocalDate.of(2026, 6, 1), 89.4), WeighIn(LocalDate.of(2026, 6, 8), 88.9)),
            ProgressText.weighIns(stored),
        )
    }

    @Test fun theChartIsSummedUpInASentence() {
        val first = WeighIn(LocalDate.of(2025, 11, 19), 92.8)
        val last = WeighIn(LocalDate.of(2026, 6, 9), 88.6)
        assertEquals("No weigh-ins yet", ProgressText.chartSummary(emptyList(), today))
        assertEquals("One weigh-in: 88.6 kg on 9 June", ProgressText.chartSummary(listOf(last), today))
        assertEquals(
            "Weight fell from 92.8 kg on 19 November 2025 to 88.6 kg on 9 June",
            ProgressText.chartSummary(listOf(first, last), today),
        )
        assertEquals(
            "Weight rose from 88.6 kg on 1 June to 89.1 kg on 9 June",
            ProgressText.chartSummary(listOf(WeighIn(LocalDate.of(2026, 6, 1), 88.6), last.copy(kilograms = 89.1)), today),
        )
        assertEquals(
            "Weight was 88.6 kg on 9 June, the same as on 1 June",
            ProgressText.chartSummary(listOf(WeighIn(LocalDate.of(2026, 6, 1), 88.62), last), today),
        )
    }

    @Test fun gridLinesAreFewAndRound() {
        assertEquals(listOf(88, 90, 92), ProgressText.gridLines(87.6, 93.8))
        assertEquals(listOf(88, 89, 90), ProgressText.gridLines(87.5, 90.5))
        assertEquals(listOf(70, 75, 80, 85, 90), ProgressText.gridLines(66.0, 94.0))
        // A flat line with a kilogram of air on both sides still has whole kilograms around it.
        assertEquals(listOf(88, 89), ProgressText.gridLines(87.6, 89.6))
        for ((low, high) in listOf(86.0 to 94.5, 30.0 to 300.0, 59.9 to 61.9, 88.0 to 90.0)) {
            val lines = ProgressText.gridLines(low, high)
            assertTrue("$low to $high gave $lines", lines.size in 2..5 && lines.all { it >= low && it <= high })
        }
    }

    @Test fun eachTestColumnShowsItsNewestResultAndTheChange() {
        val tests = listOf(
            PerformanceTestEntity(1, "2026-04-20", 1.89, 3.18, 4.39, 225.0),
            PerformanceTestEntity(2, "2026-06-01", 1.84, 3.12, 4.31, 231.0),
        )
        assertEquals(
            listOf(
                TestColumn("10 m", "1.84 s", "0.05 faster"),
                TestColumn("20 m", "3.12 s", "0.06 faster"),
                TestColumn("30 m", "4.31 s", "0.08 faster"),
                TestColumn("Jump", "231 cm", "6 further"),
            ),
            ProgressText.tests(tests),
        )
        // The order they are stored in doesn't matter: the dates decide which is the newest.
        assertEquals(ProgressText.tests(tests), ProgressText.tests(tests.reversed()))
    }

    @Test fun aResultLeftOutIsLookedUpInAnEarlierTest() {
        val tests = listOf(
            PerformanceTestEntity(1, "2026-03-01", 1.90, null, null, 220.0),
            PerformanceTestEntity(2, "2026-04-20", null, 3.20, null, 224.5),
            // Two tests on one day count in the order they were entered.
            PerformanceTestEntity(3, "2026-06-01", 1.93, null, null, null),
            PerformanceTestEntity(4, "2026-06-01", 1.90, null, null, null),
        )
        assertEquals(
            listOf(
                TestColumn("10 m", "1.90 s", "0.03 faster"),
                TestColumn("20 m", "3.20 s", "first test"),
                TestColumn("30 m", ProgressText.NONE, ""),
                TestColumn("Jump", "224.5 cm", "5 further"),
            ),
            ProgressText.tests(tests),
        )
    }

    @Test fun aMatchLineSaysTheDayAndWhatWasScored() {
        assertEquals("Tue 9 Jun", ProgressText.matchDay("2026-06-09", today))
        assertEquals("Mon 29 Dec 2025", ProgressText.matchDay("2025-12-29", today))
        assertEquals("last week", ProgressText.matchDay("last week", today))
        assertEquals("1 goal", ProgressText.matchDetail(1, 0))
        assertEquals("2 assists", ProgressText.matchDetail(0, 2))
        assertEquals("2 goals, 1 assist", ProgressText.matchDetail(2, 1))
        assertEquals("No goals or assists", ProgressText.matchDetail(0, 0))
    }

    @Test fun theOverviewListsTheLastFiveMatches() {
        // The newest first, as the storage hands them over.
        val stored = listOf("06-09", "06-07", "06-06", "06-02", "05-31", "05-30", "05-26").map { "2026-$it" }
        assertEquals(stored.take(5), ProgressText.newestMatches(stored))
        assertEquals(5, ProgressText.MATCHES_SHOWN)
        // Fewer than five are all listed, and none is listed as none.
        assertEquals(stored.take(2), ProgressText.newestMatches(stored.take(2)))
        assertEquals(emptyList<String>(), ProgressText.newestMatches(emptyList<String>()))
    }

    @Test fun aMatchWithoutARatingShowsADash() {
        assertEquals("7", ProgressText.rating(7))
        assertEquals("–", ProgressText.rating(null))
        assertEquals("rated 7 out of 10", ProgressText.ratingSpoken(7))
        assertEquals("not rated", ProgressText.ratingSpoken(null))
    }

    @Test fun typedNumbersAreReadWithinTheirRange() {
        assertEquals(88.5, ProgressText.number("88.5", Limits.weightKg)!!, 0.0)
        assertEquals(88.5, ProgressText.number("88,5", Limits.weightKg)!!, 0.0)
        assertNull(ProgressText.number("885", Limits.weightKg))
        assertNull(ProgressText.number("", Limits.weightKg))
        assertNull(ProgressText.number(".", Limits.sprintSeconds))
        assertEquals(1.8, ProgressText.number("1.8", Limits.sprintSeconds)!!, 0.0)
        assertNull(ProgressText.number("0.4", Limits.sprintSeconds))
    }

    @Test fun wordsAndNumbersAreEnglishOnEveryPhone() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("Planned to reach 67 kg around 22 September.", ProgressText.planned(88.6, 67.0, LocalDate.of(2026, 9, 22), today))
            assertEquals("Tue 9 Jun", ProgressText.matchDay("2026-06-09", today))
            assertEquals("19 Nov 2025", ProgressText.chartDay(LocalDate.of(2025, 11, 19), today))
            assertEquals("9 Jun", ProgressText.chartDay(LocalDate.of(2026, 6, 9), today))
            assertEquals("88.6", ProgressText.oneDecimal(88.6))
            assertEquals("67.5", ProgressText.trimmed(67.5))
        } finally {
            Locale.setDefault(before)
        }
    }
}
