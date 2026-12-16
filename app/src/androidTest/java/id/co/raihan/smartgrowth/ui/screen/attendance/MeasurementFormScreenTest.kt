package id.co.raihan.smartgrowth.ui.screen.attendance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.viewmodel.MeasurementFormState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MeasurementFormScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val child = testChild(
        id = 1,
        name = "Budi",
        validationStatus = id.co.raihan.smartgrowth.data.model.ValidationStatus.VERIFIED,
    )

    private fun setContent(
        form: MeasurementFormState = MeasurementFormState(),
        isSaving: Boolean = false,
        onSave: () -> Unit = {},
    ) {
        composeRule.setContent {
            Innovillage6thTheme {
                MeasurementContent(
                    child = child,
                    date = testToday(),
                    form = form,
                    isSaving = isSaving,
                    onWeightChange = {},
                    onHeightChange = {},
                    onHeadChange = {},
                    onArmChange = {},
                    onSave = onSave,
                )
            }
        }
    }

    @Test
    fun defaultForm_showsChildAndManualFields() {
        setContent()

        composeRule.onNodeWithText("Budi").assertIsDisplayed()
        composeRule.onNodeWithText("Hasil Pengukuran").assertIsDisplayed()
        composeRule.onNodeWithTag("measurement_weight").assertIsDisplayed()
        composeRule.onNodeWithTag("measurement_height").assertIsDisplayed()
        composeRule.onNodeWithTag("measurement_head").assertIsDisplayed()
        composeRule.onNodeWithTag("measurement_arm").assertIsDisplayed()
        composeRule.onNodeWithText("Simpan Pengukuran").assertIsDisplayed()
    }

    @Test
    fun saveClick_invokesCallback() {
        var saved = false
        setContent(onSave = { saved = true })

        composeRule.onNodeWithTag("measurement_save").performClick()

        assertEquals(true, saved)
    }

    @Test
    fun correctionMode_showsCorrectionLabels() {
        setContent(form = MeasurementFormState(isCorrection = true))

        composeRule.onNodeWithText("Koreksi Pengukuran").assertIsDisplayed()
        composeRule.onNodeWithTag("measurement_list")
            .performScrollToNode(hasText("Simpan Koreksi"))
        composeRule.onNodeWithText("Simpan Koreksi").assertIsDisplayed()
    }

    @Test
    fun formError_isDisplayed() {
        setContent(form = MeasurementFormState(error = "Berat badan wajib diisi."))

        composeRule.onNodeWithText("Berat badan wajib diisi.").assertIsDisplayed()
    }

    @Test
    fun saving_disablesSaveButton() {
        setContent(isSaving = true)

        composeRule.onNodeWithText("Menyimpan...").assertIsDisplayed()
        composeRule.onNodeWithTag("measurement_save").assertIsNotEnabled()
    }

    @Test
    fun loadingExisting_disablesSaveButton() {
        setContent(form = MeasurementFormState(isLoadingExisting = true))

        composeRule.onNodeWithText("Memuat pengukuran sebelumnya...").assertIsDisplayed()
        composeRule.onNodeWithTag("measurement_save").assertIsNotEnabled()
    }
}
