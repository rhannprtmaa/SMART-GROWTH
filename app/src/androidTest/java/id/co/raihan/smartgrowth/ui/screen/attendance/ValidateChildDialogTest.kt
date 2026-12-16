package id.co.raihan.smartgrowth.ui.screen.attendance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.data.utils.NikRules
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ValidateChildDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val child = testAttendanceChild(id = 21, name = "Budi")

    private fun setContent(
        onVerify: (String, String?, String?, java.time.LocalDate?) -> Unit = { _, _, _, _ -> },
        onReject: (String) -> Unit = {},
    ) {
        composeRule.setContent {
            Innovillage6thTheme {
                ValidateChildDialog(
                    childId = child.id,
                    initialName = child.name.orEmpty(),
                    initialNik = child.nik,
                    initialGender = child.gender,
                    initialBirth = child.birth,
                    validationStatus = ValidationStatus.PENDING,
                    isSubmitting = false,
                    onDismiss = {},
                    onVerify = onVerify,
                    onReject = onReject,
                )
            }
        }
    }

    @Test
    fun blankNik_allowsVerification() {
        var verifiedNik: String? = "not-called"
        setContent(onVerify = { _, nik, _, _ -> verifiedNik = nik })

        composeRule.onNodeWithText("Validasi & Lanjut").performClick()

        assertNull(verifiedNik)
    }

    @Test
    fun validNik_passesTrimmedValue() {
        var verifiedNik: String? = null
        setContent(onVerify = { _, nik, _, _ -> verifiedNik = nik })

        composeRule.onNodeWithTag("validate_child_nik")
            .performTextInput("3201010101010001")
        composeRule.onNodeWithText("Validasi & Lanjut").performClick()

        assertEquals("3201010101010001", verifiedNik)
    }

    @Test
    fun invalidNik_showsError_andDoesNotVerify() {
        var verified = false
        setContent(onVerify = { _, _, _, _ -> verified = true })

        composeRule.onNodeWithTag("validate_child_nik").performTextInput("12345")
        composeRule.onNodeWithText("Validasi & Lanjut").performClick()

        composeRule.onAllNodesWithText(NikRules.ERROR_MESSAGE)
            .onFirst()
            .assertIsDisplayed()
        assertFalse(verified)
    }
}
