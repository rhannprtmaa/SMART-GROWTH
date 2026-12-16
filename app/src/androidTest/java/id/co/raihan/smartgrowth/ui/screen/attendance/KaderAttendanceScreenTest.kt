package id.co.raihan.smartgrowth.ui.screen.attendance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.co.raihan.smartgrowth.data.model.AttendanceEntry
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.data.model.AttendanceSummary
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.data.model.summarizeAttendance
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KaderAttendanceScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val registeredEntry = testEntry(
        id = 10,
        childId = 1,
        status = AttendanceStatus.REGISTERED,
        child = testAttendanceChild(
            id = 1,
            name = "Budi",
            validationStatus = ValidationStatus.PENDING,
        ),
    )

    private val measuredEntry = testEntry(
        id = 11,
        childId = 2,
        status = AttendanceStatus.MEASURED,
        child = testAttendanceChild(
            id = 2,
            name = "Sari",
            validationStatus = ValidationStatus.VERIFIED,
        ),
    )

    private fun setContent(
        date: PosyanduDate? = openDate(),
        hasActiveDate: Boolean = date != null,
        summary: AttendanceSummary = AttendanceSummary(),
        attendanceState: UiState<List<AttendanceEntry>> = UiState.Success(emptyList()),
        entries: List<AttendanceEntry> = emptyList(),
        query: String = "",
        filter: AttendanceFilter = AttendanceFilter.ALL,
        canAddWalkIn: Boolean = true,
        onQueryChange: (String) -> Unit = {},
        onFilterChange: (AttendanceFilter) -> Unit = {},
        onOpenDate: () -> Unit = {},
        onUpdateDate: () -> Unit = {},
        onCloseDate: () -> Unit = {},
        onReopenDate: () -> Unit = {},
        onAddWalkIn: () -> Unit = {},
        onRetry: () -> Unit = {},
        onMeasure: (AttendanceEntry) -> Unit = {},
        onOpenChildren: () -> Unit = {},
        onViewResult: (Int) -> Unit = {},
        onCancelEntry: (AttendanceEntry) -> Unit = {},
        onReregister: (AttendanceEntry) -> Unit = {},
    ) {
        composeRule.setContent {
            Innovillage6thTheme {
                KaderAttendanceContent(
                    date = date,
                    hasActiveDate = hasActiveDate,
                    summary = summary,
                    attendanceState = attendanceState,
                    entries = entries,
                    query = query,
                    filter = filter,
                    canAddWalkIn = canAddWalkIn,
                    onQueryChange = onQueryChange,
                    onFilterChange = onFilterChange,
                    onOpenDate = onOpenDate,
                    onUpdateDate = onUpdateDate,
                    onCloseDate = onCloseDate,
                    onReopenDate = onReopenDate,
                    onAddWalkIn = onAddWalkIn,
                    onRetry = onRetry,
                    onMeasure = onMeasure,
                    onOpenChildren = onOpenChildren,
                    onViewResult = onViewResult,
                    onCancelEntry = onCancelEntry,
                    onReregister = onReregister,
                )
            }
        }
    }

    private fun scrollTo(tag: String) {
        composeRule.onNodeWithTag("kader_list").performScrollToNode(hasTestTag(tag))
    }

    @Test
    fun noDate_showsOpenButton_andInvokesCallback() {
        var opened = false
        setContent(
            date = null,
            hasActiveDate = false,
            onOpenDate = { opened = true },
        )

        composeRule.onNodeWithText("Belum ada tanggal posyandu.").assertIsDisplayed()
        composeRule.onNodeWithTag("kader_open_date")
            .assertIsDisplayed()
            .performClick()

        assertEquals(true, opened)
    }

    @Test
    fun openDate_showsSummaryAndCloseButton() {
        var closed = false
        setContent(onCloseDate = { closed = true })

        composeRule.onNodeWithTag("kader_summary_active").assertTextEquals("0")
        composeRule.onNodeWithTag("kader_summary_registered").assertTextEquals("0")
        composeRule.onNodeWithTag("kader_summary_measured").assertTextEquals("0")
        composeRule.onNodeWithTag("kader_summary_canceled").assertTextEquals("0")
        composeRule.onNodeWithTag("kader_close_date").performClick()

        assertEquals(true, closed)
    }

    @Test
    fun closedDate_withActiveDate_showsReopenOnly() {
        var reopened = false
        setContent(
            date = closedDate(),
            hasActiveDate = true,
            onReopenDate = { reopened = true },
        )

        composeRule.onNodeWithTag("kader_reopen_date").assertIsDisplayed()
        composeRule.onNodeWithTag("kader_new_date").assertDoesNotExist()
        composeRule.onNodeWithTag("kader_reopen_date").performClick()

        assertEquals(true, reopened)
    }

    @Test
    fun closedDate_withoutActiveDate_showsNewDate() {
        var opened = false
        setContent(
            date = closedDate(),
            hasActiveDate = false,
            onOpenDate = { opened = true },
        )

        composeRule.onNodeWithTag("kader_new_date")
            .assertIsDisplayed()
            .performClick()

        assertEquals(true, opened)
    }

    @Test
    fun entries_showParentGroupAndActions() {
        val entries = listOf(registeredEntry, measuredEntry)
        var openedChildren = false
        var corrected: AttendanceEntry? = null
        setContent(
            summary = summarizeAttendance(entries),
            attendanceState = UiState.Success(entries),
            entries = entries,
            onOpenChildren = { openedChildren = true },
            onMeasure = { corrected = it },
        )

        composeRule.onNodeWithTag("kader_list")
            .performScrollToNode(hasText("Ibu Sari"))
        composeRule.onNodeWithText("Ibu Sari").assertIsDisplayed()

        scrollTo("kader_validate_10")
        composeRule.onNodeWithText("Budi").assertIsDisplayed()
        composeRule.onNodeWithText("Buka Daftar Profil Anak").assertIsDisplayed()
        composeRule.onNodeWithTag("kader_validate_10").performClick()
        assertEquals(true, openedChildren)

        scrollTo("kader_correct_11")
        composeRule.onNodeWithText("Sari").assertIsDisplayed()
        composeRule.onNodeWithTag("kader_correct_11").performClick()
        assertEquals(11L, corrected?.id)
    }

    @Test
    fun summary_countsEntries() {
        val entries = listOf(registeredEntry, measuredEntry)
        setContent(
            summary = summarizeAttendance(entries),
            attendanceState = UiState.Success(entries),
            entries = entries,
        )

        composeRule.onNodeWithTag("kader_summary_active").assertTextEquals("2")
        composeRule.onNodeWithTag("kader_summary_registered").assertTextEquals("1")
        composeRule.onNodeWithTag("kader_summary_measured").assertTextEquals("1")
        composeRule.onNodeWithTag("kader_summary_canceled").assertTextEquals("0")
    }

    @Test
    fun canceledEntry_showsReregister() {
        val entry = testEntry(
            id = 12,
            childId = 1,
            status = AttendanceStatus.CANCELED,
            child = testAttendanceChild(
                id = 1,
                name = "Budi",
                validationStatus = ValidationStatus.PENDING,
            ),
        )
        var reregistered: AttendanceEntry? = null
        setContent(
            summary = summarizeAttendance(listOf(entry)),
            attendanceState = UiState.Success(listOf(entry)),
            entries = listOf(entry),
            onReregister = { reregistered = it },
        )

        scrollTo("kader_reregister_12")
        composeRule.onNodeWithTag("kader_reregister_12")
            .assertIsEnabled()
            .performClick()

        assertEquals(12L, reregistered?.id)
    }

    @Test
    fun closedDate_registered_showsClosedMessage() {
        val entry = testEntry(
            id = 10,
            childId = 1,
            status = AttendanceStatus.REGISTERED,
            child = testAttendanceChild(
                id = 1,
                name = "Budi",
                validationStatus = ValidationStatus.VERIFIED,
            ),
        )
        setContent(
            date = closedDate(),
            summary = summarizeAttendance(listOf(entry)),
            attendanceState = UiState.Success(listOf(entry)),
            entries = listOf(entry),
        )

        composeRule.onNodeWithTag("kader_reopen_date").assertIsDisplayed()
        scrollTo("kader_entry_10")
        composeRule.onNode(
            hasText("Pendaftaran ditutup") and
                hasAnyAncestor(hasTestTag("kader_entry_10"))
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("kader_measure_10").assertDoesNotExist()
    }

    @Test
    fun closedDate_measured_showsResultOnly() {
        setContent(
            date = closedDate(),
            summary = summarizeAttendance(listOf(measuredEntry)),
            attendanceState = UiState.Success(listOf(measuredEntry)),
            entries = listOf(measuredEntry),
        )

        scrollTo("kader_result_11")
        composeRule.onNodeWithTag("kader_result_11").assertIsDisplayed()
        composeRule.onNodeWithTag("kader_correct_11").assertDoesNotExist()
    }

    @Test
    fun futureDate_verified_showsNotYetMeasurable() {
        val entry = testEntry(
            id = 10,
            childId = 1,
            status = AttendanceStatus.REGISTERED,
            child = testAttendanceChild(
                id = 1,
                name = "Budi",
                validationStatus = ValidationStatus.VERIFIED,
            ),
        )
        setContent(
            date = openDate(date = testToday().plusDays(1)),
            summary = summarizeAttendance(listOf(entry)),
            attendanceState = UiState.Success(listOf(entry)),
            entries = listOf(entry),
        )

        scrollTo("kader_entry_10")
        composeRule.onNodeWithText("Belum bisa diukur").assertIsDisplayed()
        composeRule.onNodeWithTag("kader_measure_10").assertDoesNotExist()
    }

    @Test
    fun filter_click_reportsSelection() {
        var selected: AttendanceFilter? = null
        setContent(onFilterChange = { selected = it })

        scrollTo("kader_filter_measured")
        composeRule.onNodeWithTag("kader_filter_measured").performClick()

        assertEquals(AttendanceFilter.MEASURED, selected)
    }

    @Test
    fun search_typing_reportsQuery() {
        var query = ""
        setContent(onQueryChange = { query = it })

        composeRule.onNodeWithTag("kader_search").performTextInput("sari")

        assertEquals("sari", query)
    }

    @Test
    fun cancel_click_reportsEntry() {
        var canceled: AttendanceEntry? = null
        setContent(
            summary = summarizeAttendance(listOf(registeredEntry)),
            attendanceState = UiState.Success(listOf(registeredEntry)),
            entries = listOf(registeredEntry),
            onCancelEntry = { canceled = it },
        )

        scrollTo("kader_cancel_10")
        composeRule.onNodeWithTag("kader_cancel_10").performClick()

        assertEquals(10L, canceled?.id)
    }

    @Test
    fun walkIn_disabledWhenLimitReached() {
        setContent(canAddWalkIn = false)

        composeRule.onNodeWithTag("kader_add_walkin").assertIsNotEnabled()
    }

    @Test
    fun emptyEntries_showsEmptyState() {
        setContent()

        composeRule.onNodeWithTag("kader_list")
            .performScrollToNode(hasText("Belum ada anak terdaftar."))
        composeRule.onNodeWithText("Belum ada anak terdaftar.").assertIsDisplayed()
    }
}
