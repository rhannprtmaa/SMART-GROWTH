package id.co.raihan.smartgrowth.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeasurementInputTest {

    @Test
    fun `parse menerima titik dan koma`() {
        assertEquals(10.5, MeasurementViewModel.parseDecimal("10.5")!!, 0.0)
        assertEquals(10.5, MeasurementViewModel.parseDecimal("10,5")!!, 0.0)
        assertEquals(0.5, MeasurementViewModel.parseDecimal(".5")!!, 0.0)
    }

    @Test
    fun `parse menolak input kosong atau bukan angka`() {
        assertNull(MeasurementViewModel.parseDecimal(""))
        assertNull(MeasurementViewModel.parseDecimal("   "))
        assertNull(MeasurementViewModel.parseDecimal("abc"))
        assertNull(MeasurementViewModel.parseDecimal("1.2.3"))
    }

    @Test
    fun `sanitize menormalkan koma dan membatasi desimal`() {
        assertEquals("10.5", MeasurementViewModel.sanitizeDecimal("10,5"))
        assertEquals("10.55", MeasurementViewModel.sanitizeDecimal("10,555"))
        assertEquals("12.3", MeasurementViewModel.sanitizeDecimal("abc12.3"))
        assertEquals("150", MeasurementViewModel.sanitizeDecimal("150"))
        assertEquals("150.5", MeasurementViewModel.sanitizeDecimal("150.5"))
    }

    @Test
    fun `format menampilkan angka tanpa desimal trailing`() {
        assertEquals("10", MeasurementViewModel.formatDecimal(10.0))
        assertEquals("10.5", MeasurementViewModel.formatDecimal(10.5))
        assertEquals("10.25", MeasurementViewModel.formatDecimal(10.25))
        assertEquals("", MeasurementViewModel.formatDecimal(null))
    }
}
