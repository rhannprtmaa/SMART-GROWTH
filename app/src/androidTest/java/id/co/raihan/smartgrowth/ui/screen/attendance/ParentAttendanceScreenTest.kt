package id.co.raihan.smartgrowth.ui.screen.attendance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.co.raihan.smartgrowth.data.model.AttendanceEntry
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ParentAttendanceScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val children = listOf(
        testChild(id = 1, name = "Budi"),
        testChild(id = 2, name = "Sari"),
    )

    private fun setContent(
        date: PosyanduDate? = openDate(),
        registrationDate: PosyanduDate? = date,
        isReadOnly: Boolean = false,
        childrenState: UiState<List<ChildSummary>> = UiState.Success(children),
        entries: List<AttendanceEntry> = emptyList(),
        selectedIds: Set<Int> = emptySet(),
        onToggleChild: (Int) -> Unit = {},
        onCancel: (Int) -> Unit = {},
        onRegister: () -> Unit = {},
        onViewResult: (Int) -> Unit = {},
        onRetryChildren: () -> Unit = {},
    ) {
        composeRule.setContent {
            Innovillage6thTheme {
                ParentAttendanceContent(
                    date = date,
                    registrationDate = registrationDate,
                    isReadOnly = isReadOnly,
                    childrenState = childrenState,
                    entries = entries,
                    selectedIds = selectedIds,
                    onToggleChild = onToggleChild,
                    onCancel = onCancel,
                    onRegister = onRegister,
                    onViewResult = onViewResult,
                    onRetryChildren = onRetryChildren,
                )
            }
        }
    }

    private fun scrollTo(tag: String) {
        composeRule.onNodeWithTag("parent_list").performScrollToNode(hasTestTag(tag))
    }

    @Test
    fun noDate_showsEmptyDateMessage_withoutRegisterButton() {
        setContent(date = null, registrationDate = null)

        composeRule.onNodeWithText(
            "Belum ada tanggal posyandu yang dibuka kader."
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("parent_register").assertDoesNotExist()
    }

    @Test
    fun twoChildren_areListed() {
        setContent()

        composeRule.onNodeWithTag("parent_child_1").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_child_2").assertExists()
        composeRule.onNodeWithText("Budi").assertIsDisplayed()
        composeRule.onNodeWithText("Sari").assertExists()
    }

    @Test
    fun checkbox_click_reportsToggledChild() {
        var toggledChild: Int? = null
        setContent(onToggleChild = { toggledChild = it })

        composeRule.onNodeWithTag("parent_check_1").performClick()

        assertEquals(1, toggledChild)
    }

    @Test
    fun selectedChild_enablesRegister_andInvokesCallback() {
        var registered = false
        setContent(
            selectedIds = setOf(1),
            onRegister = { registered = true },
        )

        scrollTo("parent_register")
        composeRule.onNodeWithTag("parent_register")
            .assertIsEnabled()
            .performClick()

        assertTrue(registered)
    }

    @Test
    fun noSelection_disablesRegisterButton() {
        setContent()

        scrollTo("parent_register")
        composeRule.onNodeWithTag("parent_register").assertIsNotEnabled()
    }

    @Test
    fun registeredEntry_showsCancel_andInvokesCallback() {
        var canceledChild: Int? = null
        val entry = testEntry(
            id = 10,
            childId = 1,
            status = AttendanceStatus.REGISTERED,
        )
        setContent(
            entries = listOf(entry),
            onCancel = { canceledChild = it },
        )

        scrollTo("parent_cancel_1")
        composeRule.onNodeWithTag("parent_cancel_1").performClick()

        assertEquals(1, canceledChild)
    }

    @Test
    fun measuredEntry_showsResult_andInvokesCallback() {
        var resultChild: Int? = null
        val entry = testEntry(
            id = 11,
            childId = 1,
            status = AttendanceStatus.MEASURED,
        )
        setContent(
            entries = listOf(entry),
            onViewResult = { resultChild = it },
        )

        scrollTo("parent_result_1")
        composeRule.onNodeWithTag("parent_result_1").performClick()

        assertEquals(1, resultChild)
    }

    @Test
    fun readOnly_showsHistoryNotice_withoutRegisterButton() {
        setContent(
            registrationDate = null,
            isReadOnly = true,
        )

        composeRule.onNodeWithText(
            "Pendaftaran sedang tidak dibuka. Daftar ini hanya " +
                "riwayat terakhir dan tidak dapat diubah.",
            substring = true,
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("parent_register").assertDoesNotExist()
        composeRule.onNodeWithTag("parent_check_1").assertIsNotEnabled()
    }
}
