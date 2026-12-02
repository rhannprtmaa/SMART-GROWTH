package id.co.raihan.smartgrowth.data.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class WitaDateTest {

    private fun fixedClock(instant: String): Clock =
        Clock.fixed(Instant.parse(instant), ZoneId.of("UTC"))

    @Test
    fun `todayWita memakai tanggal WITA setelah tengah malam`() {
        val clock = fixedClock("2026-11-30T16:30:00Z")

        assertEquals(LocalDate.of(2026, 12, 1), WitaDate.todayWita(clock))
    }

    @Test
    fun `todayWita masih tanggal sebelumnya sebelum tengah malam WITA`() {
        val clock = fixedClock("2026-11-30T15:59:59Z")

        assertEquals(LocalDate.of(2026, 11, 30), WitaDate.todayWita(clock))
    }

    @Test
    fun `parse menerima ISO dan menolak nilai tidak valid`() {
        assertEquals(LocalDate.of(2026, 12, 1), WitaDate.parse("2026-12-01"))
        assertNull(WitaDate.parse("01-12-2026"))
        assertNull(WitaDate.parse(""))
        assertNull(WitaDate.parse(null))
    }

    @Test
    fun `toIso dan format menampilkan tanggal Indonesia`() {
        val date = LocalDate.of(2026, 12, 1)

        assertEquals("2026-12-01", WitaDate.toIso(date))
        assertEquals("1 Desember 2026", WitaDate.format(date))
        assertEquals("1 Des 2026", WitaDate.formatShort(date))
        assertEquals("Selasa, 1 Desember 2026", WitaDate.formatWithDay(date))
    }

    @Test
    fun `formatAge memakai hari ini WITA dan menolak tanggal lahir masa depan`() {
        val today = LocalDate.of(2026, 12, 1)

        assertEquals("1 th 0 bl", WitaDate.formatAge(LocalDate.of(2025, 12, 1), today))
        assertEquals("8 bl 3 hr", WitaDate.formatAge(LocalDate.of(2026, 3, 28), today))
        assertEquals("10 hr", WitaDate.formatAge(LocalDate.of(2026, 11, 21), today))
        assertEquals("-", WitaDate.formatAge(null, today))
        assertEquals("-", WitaDate.formatAge(today.plusDays(1), today))
    }

    @Test
    fun `predikat tanggal memakai hari ini WITA`() {
        val today = LocalDate.of(2026, 12, 1)

        assertTrue(WitaDate.isToday(today, today))
        assertTrue(WitaDate.isPast(today.minusDays(1), today))
        assertFalse(WitaDate.isPast(today, today))
        assertTrue(WitaDate.isTodayOrPast(today, today))
        assertTrue(WitaDate.isTodayOrFuture(today, today))
        assertFalse(WitaDate.isTodayOrFuture(today.minusDays(1), today))
        assertFalse(WitaDate.isTodayOrPast(today.plusDays(1), today))
    }
}
