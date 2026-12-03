package id.co.raihan.smartgrowth.data.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NikRulesTest {

    @Test
    fun `NIK kosong dianggap valid karena opsional`() {
        assertTrue(NikRules.isValid(""))
        assertTrue(NikRules.isValid("   "))
        assertNull(NikRules.errorMessage(""))
    }

    @Test
    fun `NIK tepat 16 digit dianggap valid`() {
        val nik = "3201010101010001"

        assertTrue(NikRules.isComplete(nik))
        assertTrue(NikRules.isValid(nik))
        assertNull(NikRules.errorMessage(nik))
    }

    @Test
    fun `NIK kurang atau lebih dari 16 digit ditolak`() {
        assertFalse(NikRules.isValid("320101010101000"))
        assertFalse(NikRules.isValid("32010101010100011"))
        assertEquals(NikRules.ERROR_MESSAGE, NikRules.errorMessage("320101010101000"))
    }

    @Test
    fun `NIK dengan huruf atau spasi ditolak`() {
        assertFalse(NikRules.isValid("32010101010100AB"))
        assertFalse(NikRules.isValid("3201 0101 0101 0001"))
        assertEquals(NikRules.ERROR_MESSAGE, NikRules.errorMessage("32010101010100AB"))
    }
}
