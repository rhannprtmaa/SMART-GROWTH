package id.co.raihan.smartgrowth.data.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PasswordRulesTest {

    @Test
    fun `password saat ini wajib diisi`() {
        assertEquals(
            PasswordRules.CURRENT_REQUIRED,
            PasswordRules.errorMessage("", "PasswordBaru1", "PasswordBaru1")
        )
    }

    @Test
    fun `password baru wajib diisi`() {
        assertEquals(
            PasswordRules.NEW_REQUIRED,
            PasswordRules.errorMessage("PasswordLama1", "", "")
        )
    }

    @Test
    fun `password baru minimal delapan karakter`() {
        assertEquals(
            PasswordRules.TOO_SHORT,
            PasswordRules.errorMessage("PasswordLama1", "Pendek1", "Pendek1")
        )
    }

    @Test
    fun `password baru harus berbeda dari password saat ini`() {
        assertEquals(
            PasswordRules.SAME_AS_CURRENT,
            PasswordRules.errorMessage(
                "PasswordSama1",
                "PasswordSama1",
                "PasswordSama1"
            )
        )
    }

    @Test
    fun `konfirmasi password harus sama`() {
        assertEquals(
            PasswordRules.CONFIRM_MISMATCH,
            PasswordRules.errorMessage(
                "PasswordLama1",
                "PasswordBaru1",
                "PasswordBaru2"
            )
        )
    }

    @Test
    fun `password baru yang valid tidak menghasilkan error`() {
        assertNull(
            PasswordRules.errorMessage(
                "PasswordLama1",
                "PasswordBaru1",
                "PasswordBaru1"
            )
        )
    }

    @Test
    fun `tepat delapan karakter dianggap valid`() {
        assertNull(
            PasswordRules.errorMessage("lama1234", "baru1234", "baru1234")
        )
    }
}
