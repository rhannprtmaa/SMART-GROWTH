package id.co.raihan.smartgrowth.ui.screen.attendance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalkInChildCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val child = testChild(id = 7, name = "Budi")

    private fun setContent(
        entryStatus: AttendanceStatus? = null,
        isSubmitting: Boolean = false,
        enabled: Boolean = true,
        onClick: () -> Unit = {},
    ) {
        composeRule.setContent {
            Innovillage6thTheme {
                WalkInChildCard(
                    child = child,
                    entryStatus = entryStatus,
                    isSubmitting = isSubmitting,
                    enabled = enabled,
                    onClick = onClick,
                )
            }
        }
    }

    @Test
    fun card_showsChild_andAddButton() {
        setContent()

        composeRule.onNodeWithTag("walkin_child_7").assertIsDisplayed()
        composeRule.onNodeWithText("Budi").assertIsDisplayed()
        composeRule.onNodeWithText("Tambahkan").assertIsDisplayed()
    }

    @Test
    fun addClick_invokesCallback() {
        var clicked = false
        setContent(onClick = { clicked = true })

        composeRule.onNodeWithTag("walkin_add_7").performClick()

        assertEquals(true, clicked)
    }

    @Test
    fun submitting_showsProgressLabel() {
        setContent(isSubmitting = true)

        composeRule.onNodeWithText("Menambahkan...").assertIsDisplayed()
    }

    @Test
    fun disabled_disablesAddButton() {
        setContent(enabled = false)

        composeRule.onNodeWithTag("walkin_add_7").assertIsNotEnabled()
    }

    @Test
    fun canceledEntry_showsStatusChip() {
        setContent(entryStatus = AttendanceStatus.CANCELED)

        composeRule.onNodeWithText("Dibatalkan").assertIsDisplayed()
    }
}
