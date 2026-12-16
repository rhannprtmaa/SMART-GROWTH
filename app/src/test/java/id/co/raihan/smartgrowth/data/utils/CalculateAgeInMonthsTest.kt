package id.co.raihan.smartgrowth.data.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculateAgeInMonthsTest {

    @Test
    fun `usia pecahan dihitung dari selisih hari`() {
        val months = calculateAgeInMonths(
            birth = "2022-01-01",
            measuredAt = "2023-01-01"
        )

        assertEquals(365 / 30.4375, months, 0.0001)
    }

    @Test
    fun `tanggal ukur sama dengan tanggal lahir menghasilkan nol`() {
        val months = calculateAgeInMonths(
            birth = "2023-05-10",
            measuredAt = "2023-05-10"
        )

        assertEquals(0.0, months, 0.0)
    }

    @Test
    fun `tanggal ukur sebelum tanggal lahir dibatasi nol`() {
        val months = calculateAgeInMonths(
            birth = "2023-05-10",
            measuredAt = "2023-05-01"
        )

        assertEquals(0.0, months, 0.0)
    }

    @Test
    fun `format tanggal tidak valid menghasilkan nol`() {
        assertEquals(0.0, calculateAgeInMonths("", "2023-05-10"), 0.0)
        assertEquals(0.0, calculateAgeInMonths("2023-05-10", ""), 0.0)
        assertEquals(0.0, calculateAgeInMonths("-", "2023-05-10"), 0.0)
        assertEquals(0.0, calculateAgeInMonths("bukan-tanggal", "2023-05-10"), 0.0)
    }
}
