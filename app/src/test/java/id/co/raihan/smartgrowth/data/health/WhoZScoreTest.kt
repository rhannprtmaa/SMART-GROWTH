package id.co.raihan.smartgrowth.data.health

import id.co.raihan.smartgrowth.data.model.ChartData
import id.co.raihan.smartgrowth.ui.screen.detail.provideFemaleTbUsia
import id.co.raihan.smartgrowth.ui.screen.detail.provideMaleTbUsia2Year
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class WhoZScoreTest {

    @Test
    fun `boy 24 months at median is normal`() {
        val result = available(assessHaz("L", 24, 87.1))

        assertEquals(-0.0053, result.zScore, 0.02)
        assertEquals(HazCategory.NORMAL, result.category)
    }

    @Test
    fun `boy 24 months at minus 2 SD is stunted`() {
        val result = available(assessHaz("L", 24, 81.0))

        assertEquals(-2.0019, result.zScore, 0.02)
        assertEquals(HazCategory.STUNTED, result.category)
    }

    @Test
    fun `boy 24 months near minus 3 SD is still stunted`() {
        val result = available(assessHaz("L", 24, 78.0))

        assertEquals(-2.9838, result.zScore, 0.02)
        assertEquals(HazCategory.STUNTED, result.category)
    }

    @Test
    fun `boy 24 months below minus 3 SD is severely stunted`() {
        val result = available(assessHaz("L", 24, 77.0))

        assertEquals(-3.3112, result.zScore, 0.02)
        assertEquals(HazCategory.SEVERELY_STUNTED, result.category)
    }

    @Test
    fun `girl 24 months at median is normal`() {
        val result = available(assessHaz("P", 24, 85.7))

        assertEquals(-0.0047, result.zScore, 0.02)
        assertEquals(HazCategory.NORMAL, result.category)
    }

    @Test
    fun `girl 24 months below the minus 2 SD line is stunted`() {
        val result = available(assessHaz("P", 24, 79.2))

        assertEquals(-2.019, result.zScore, 0.02)
        assertEquals(HazCategory.STUNTED, result.category)
    }

    @Test
    fun `girl 24 months below minus 3 SD is severely stunted`() {
        val result = available(assessHaz("P", 24, 76.0))

        assertEquals(-3.0113, result.zScore, 0.02)
        assertEquals(HazCategory.SEVERELY_STUNTED, result.category)
    }

    @Test
    fun `category boundaries follow Permenkes`() {
        assertEquals(HazCategory.SEVERELY_STUNTED, classifyHaz(-3.01))
        assertEquals(HazCategory.STUNTED, classifyHaz(-3.0))
        assertEquals(HazCategory.STUNTED, classifyHaz(-2.01))
        assertEquals(HazCategory.NORMAL, classifyHaz(-2.0))
        assertEquals(HazCategory.NORMAL, classifyHaz(2.0))
        assertEquals(HazCategory.NORMAL, classifyHaz(3.0))
        assertEquals(HazCategory.TALL, classifyHaz(3.01))
    }

    @Test
    fun `missing height is not classified`() {
        val result = assessHaz("L", 24, null)

        assertTrue(result is HazAssessment.Unavailable)
        assertEquals(
            "Data tinggi belum tersedia",
            (result as HazAssessment.Unavailable).title
        )
    }

    @Test
    fun `zero and non finite height are not classified`() {
        assertTrue(assessHaz("L", 24, 0.0) is HazAssessment.Unavailable)
        assertTrue(assessHaz("L", 24, -1.0) is HazAssessment.Unavailable)
        assertTrue(assessHaz("L", 24, Double.NaN) is HazAssessment.Unavailable)
        assertTrue(assessHaz("L", 24, Double.POSITIVE_INFINITY) is HazAssessment.Unavailable)
    }

    @Test
    fun `age outside WHO range is not classified`() {
        val tooYoung = assessHaz("L", -1, 50.0)
        val tooOld = assessHaz("L", 61, 110.0)

        assertTrue(tooYoung is HazAssessment.Unavailable)
        assertEquals(
            "Di luar cakupan WHO",
            (tooYoung as HazAssessment.Unavailable).title
        )
        assertTrue(tooOld is HazAssessment.Unavailable)
        assertEquals(
            "Di luar cakupan WHO",
            (tooOld as HazAssessment.Unavailable).title
        )
    }

    @Test
    fun `unknown gender is not classified`() {
        val result = assessHaz("X", 24, 87.0)

        assertTrue(result is HazAssessment.Unavailable)
        assertEquals(
            "Data jenis kelamin tidak valid",
            (result as HazAssessment.Unavailable).title
        )
    }

    @Test
    fun `lms table covers every month from 0 to 60`() {
        (0..60).forEach { month ->
            assertNotNull("LMS laki-laki bulan $month", WhoHazLms.forAge("L", month))
            assertNotNull("LMS perempuan bulan $month", WhoHazLms.forAge("P", month))
        }

        assertNull(WhoHazLms.forAge("L", -1))
        assertNull(WhoHazLms.forAge("L", 61))
        assertNull(WhoHazLms.forAge("X", 24))
    }

    @Test
    fun `lms table reproduces the WHO chart lines used by the app`() {
        assertLmsMatchesChart("L", provideMaleTbUsia2Year())
        assertLmsMatchesChart("P", provideFemaleTbUsia())
    }

    private fun assertLmsMatchesChart(gender: String, chart: ChartData) {
        val zScores = listOf(-3.0, -2.0, -1.0, 0.0, 1.0, 2.0, 3.0)

        chart.xValues.forEachIndexed { column, x ->
            val ageMonths = x.toInt()
            val lms = WhoHazLms.forAge(gender, ageMonths)
                ?: error("LMS tidak ditemukan untuk gender=$gender usia=$ageMonths")

            zScores.forEachIndexed { row, z ->
                val expected = lms.m *
                    (1.0 + z * lms.l * lms.s).pow(1.0 / lms.l)
                val actual = chart.lines[row][column]

                assertEquals(
                    "gender=$gender usia=$ageMonths z=$z",
                    expected,
                    actual,
                    0.1
                )
            }
        }
    }

    private fun available(result: HazAssessment): HazClassification {
        assertTrue("Hasil seharusnya tersedia, tetapi: $result", result is HazAssessment.Available)
        return (result as HazAssessment.Available).classification
    }
}
