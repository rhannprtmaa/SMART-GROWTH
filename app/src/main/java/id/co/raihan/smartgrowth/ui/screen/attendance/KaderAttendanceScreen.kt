package id.co.raihan.smartgrowth.ui.screen.attendance

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import id.co.raihan.smartgrowth.data.model.AttendanceEntry
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.data.model.AttendanceSummary
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.data.model.PosyanduStatus
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.data.utils.PosyanduRules
import id.co.raihan.smartgrowth.data.utils.WitaDate
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.AttendanceStatusChip
import id.co.raihan.smartgrowth.ui.components.ButtonCustom
import id.co.raihan.smartgrowth.ui.components.EmptyState
import id.co.raihan.smartgrowth.ui.components.ErrorState
import id.co.raihan.smartgrowth.ui.components.LoadingState
import id.co.raihan.smartgrowth.ui.components.PosyanduDateBanner
import id.co.raihan.smartgrowth.ui.components.SearchField
import id.co.raihan.smartgrowth.ui.components.ValidationStatusChip
import id.co.raihan.smartgrowth.ui.theme.Elevation
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.viewmodel.PosyanduViewModel

internal enum class AttendanceFilter(val label: String) {
    ALL("Semua"),
    REGISTERED("Belum diukur"),
    MEASURED("Selesai"),
    NEED_VALIDATION("Perlu validasi"),
}

private enum class ValidationAction { VERIFY, REJECT }

/**
 * KDR-01..KDR-05: layar kerja kader untuk satu tanggal Posyandu.
 *
 * Daftar dikelompokkan per orang tua. Semua aksi tulis memakai RPC lewat
 * [PosyanduViewModel]; layar hanya menampilkan tombol yang diizinkan aturan.
 */
@Composable
fun KaderAttendanceScreen(
    navController: NavController,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val viewModel: PosyanduViewModel = viewModel()
    val today = remember { WitaDate.todayWita() }

    val activeState by viewModel.activeDateState.collectAsState()
    val latestState by viewModel.latestDateState.collectAsState()
    val attendanceState by viewModel.attendanceState.collectAsState()
    val summary by viewModel.attendanceSummary.collectAsState()
    val actionState by viewModel.actionState.collectAsState()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AttendanceFilter.ALL) }
    var showOpenDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showCloseDialog by remember { mutableStateOf(false) }
    var validationTarget by remember { mutableStateOf<AttendanceEntry?>(null) }
    var validationAction by remember { mutableStateOf<ValidationAction?>(null) }
    var continueToMeasure by remember { mutableStateOf(false) }

    val activeDate = (activeState as? UiState.Success)?.data
    val latestDate = (latestState as? UiState.Success)?.data
    val displayDate = activeDate ?: latestDate
    val entries = (attendanceState as? UiState.Success)?.data.orEmpty()
    val canMeasureNow = displayDate?.let {
        it.status == PosyanduStatus.OPEN && !it.date.isAfter(today)
    } == true
    val canAddWalkIn = canMeasureNow

    LaunchedEffect(Unit) {
        viewModel.loadDashboard()
        viewModel.loadChildren()
    }

    LaunchedEffect(displayDate?.id) {
        displayDate?.let { viewModel.loadAttendance(it.date) }
    }

    LaunchedEffect(actionState) {
        when (val state = actionState) {
            is UiState.Success -> {
                Toast.makeText(context, state.data, Toast.LENGTH_SHORT).show()

                if (validationAction != null) {
                    val target = validationTarget
                    val shouldMeasure = validationAction == ValidationAction.VERIFY &&
                        continueToMeasure
                    validationTarget = null
                    validationAction = null
                    continueToMeasure = false

                    if (shouldMeasure && target != null) {
                        navController.navigate(
                            "measure_attendance/${WitaDate.toIso(target.date)}/${target.childId}"
                        )
                    }
                }

                showOpenDialog = false
                showUpdateDialog = false
                showCloseDialog = false
                viewModel.clearAction()
            }

            is UiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                validationAction = null
                continueToMeasure = false
                viewModel.clearAction()
            }

            else -> Unit
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        AppTopBar(
            title = "Daftar Hadir Posyandu",
            showBack = true,
            onBackClick = { navController.popBackStack() }
        )

        when {
            activeState is UiState.Loading && latestState is UiState.Loading ->
                LoadingState()

            activeState is UiState.Error && latestState is UiState.Error ->
                ErrorState(
                    message = (activeState as UiState.Error).message,
                    onRetry = { viewModel.loadDashboard() }
                )

            else -> KaderAttendanceContent(
                date = displayDate,
                hasActiveDate = activeDate != null,
                summary = summary,
                attendanceState = attendanceState,
                entries = entries,
                query = query,
                filter = filter,
                canAddWalkIn = canAddWalkIn,
                onQueryChange = { query = it },
                onFilterChange = { filter = it },
                onOpenDate = { showOpenDialog = true },
                onUpdateDate = { showUpdateDialog = true },
                onCloseDate = { showCloseDialog = true },
                onReopenDate = { displayDate?.let { viewModel.reopenDate(it.id) } },
                onAddWalkIn = {
                    displayDate?.let {
                        navController.navigate("walk_in/${WitaDate.toIso(it.date)}")
                    }
                },
                onRetry = { viewModel.loadDashboard() },
                onMeasure = { entry ->
                    navController.navigate(
                        "measure_attendance/${WitaDate.toIso(entry.date)}/${entry.childId}"
                    )
                },
                onValidate = { entry ->
                    if (canMeasureNow && entry.child?.validationStatus != ValidationStatus.VERIFIED) {
                        continueToMeasure = true
                    } else {
                        continueToMeasure = false
                    }
                    validationTarget = entry
                },
                onViewResult = { childId ->
                    navController.navigate("detail_child/$childId")
                },
                onCancelEntry = { entry ->
                    viewModel.cancelAttendance(entry.date, entry.childId)
                },
                onReregister = { entry ->
                    viewModel.addWalkIn(entry.date, entry.childId)
                }
            )
        }
    }

    if (showOpenDialog) {
        OpenPosyanduDateDialog(
            title = "Buka Tanggal Posyandu",
            confirmLabel = "Buka",
            onDismiss = { showOpenDialog = false },
            onConfirm = { date ->
                viewModel.openDate(date)
            }
        )
    }

    if (showUpdateDialog && displayDate != null) {
        OpenPosyanduDateDialog(
            title = "Ubah Tanggal Posyandu",
            confirmLabel = "Simpan",
            initialDate = displayDate.date,
            onDismiss = { showUpdateDialog = false },
            onConfirm = { date ->
                viewModel.updateDate(displayDate.id, date)
            }
        )
    }

    if (showCloseDialog && displayDate != null) {
        AlertDialog(
            onDismissRequest = { showCloseDialog = false },
            title = {
                Text(
                    text = "Tutup Pendaftaran?",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = "Masih ada ${summary.registered} anak yang belum diukur. " +
                        "Setelah ditutup, pendaftaran dan pengukuran baru tidak " +
                        "dapat dilakukan sampai dibuka kembali.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                ButtonCustom(
                    label = "Tutup",
                    modifier = Modifier.padding(horizontal = Spacing.S),
                    onClick = { viewModel.closeDate(displayDate.id) },
                    enabled = actionState !is UiState.Loading
                )
            },
            dismissButton = {
                TextButton(onClick = { showCloseDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    validationTarget?.child?.let { child ->
        ValidateChildDialog(
            child = child,
            isSubmitting = actionState is UiState.Loading,
            onDismiss = {
                if (actionState !is UiState.Loading) {
                    validationTarget = null
                    validationAction = null
                }
            },
            onVerify = { name, nik, gender, birth ->
                validationAction = ValidationAction.VERIFY
                viewModel.verifyChild(
                    date = displayDate?.date ?: today,
                    childId = child.id,
                    name = name,
                    nik = nik,
                    gender = gender,
                    birth = birth
                )
            },
            onReject = { note ->
                validationAction = ValidationAction.REJECT
                viewModel.rejectChild(
                    date = displayDate?.date ?: today,
                    childId = child.id,
                    note = note
                )
            }
        )
    }
}

@Composable
internal fun KaderAttendanceContent(
    date: PosyanduDate?,
    hasActiveDate: Boolean,
    summary: AttendanceSummary,
    attendanceState: UiState<List<AttendanceEntry>>,
    entries: List<AttendanceEntry>,
    query: String,
    filter: AttendanceFilter,
    canAddWalkIn: Boolean,
    onQueryChange: (String) -> Unit,
    onFilterChange: (AttendanceFilter) -> Unit,
    onOpenDate: () -> Unit,
    onUpdateDate: () -> Unit,
    onCloseDate: () -> Unit,
    onReopenDate: () -> Unit,
    onAddWalkIn: () -> Unit,
    onRetry: () -> Unit,
    onMeasure: (AttendanceEntry) -> Unit,
    onValidate: (AttendanceEntry) -> Unit,
    onViewResult: (Int) -> Unit,
    onCancelEntry: (AttendanceEntry) -> Unit,
    onReregister: (AttendanceEntry) -> Unit,
) {
    val filteredEntries = remember(entries, query, filter) {
        entries.filter { entry ->
            val matchesFilter = when (filter) {
                AttendanceFilter.ALL -> true
                AttendanceFilter.REGISTERED ->
                    entry.status == AttendanceStatus.REGISTERED
                AttendanceFilter.MEASURED ->
                    entry.status == AttendanceStatus.MEASURED
                AttendanceFilter.NEED_VALIDATION ->
                    entry.status != AttendanceStatus.CANCELED &&
                        entry.child?.validationStatus != ValidationStatus.VERIFIED
            }
            val matchesQuery = query.isBlank() ||
                entry.child?.name?.contains(query, ignoreCase = true) == true ||
                entry.child?.parentName?.contains(query, ignoreCase = true) == true
            matchesFilter && matchesQuery
        }
    }
    val groups = remember(filteredEntries) {
        filteredEntries
            .groupBy { it.child?.parentName?.takeUnless(String::isBlank) ?: "Orang tua" }
            .toList()
            .sortedBy { it.first.lowercase() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("kader_list"),
        contentPadding = PaddingValues(
            start = Spacing.XL,
            end = Spacing.XL,
            top = Spacing.L,
            bottom = Spacing.XXL
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.M)
    ) {
        item {
            PosyanduDateBanner(
                date = date?.date,
                status = date?.status ?: PosyanduStatus.UNKNOWN,
                description = if (date == null) {
                    "Buka tanggal pelaksanaan agar orang tua dapat mendaftar."
                } else {
                    "Klik aksi di bawah untuk mengelola pendaftaran."
                }
            )
        }

        if (date == null) {
            item {
                EmptyState(
                    title = "Belum ada tanggal posyandu.",
                    description = "Buka tanggal pelaksanaan terlebih dahulu."
                )
            }
            item {
                ButtonCustom(
                    label = "Buka Pendaftaran",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kader_open_date"),
                    onClick = onOpenDate
                )
            }
            return@LazyColumn
        }

        item {
            AttendanceSummaryStrip(summary = summary)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S)
                ) {
                    if (date.status == PosyanduStatus.OPEN) {
                        ButtonCustom(
                            label = "Tutup Pendaftaran",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kader_close_date"),
                            onClick = onCloseDate
                        )
                    } else {
                        ButtonCustom(
                            label = "Buka Kembali",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kader_reopen_date"),
                            onClick = onReopenDate
                        )
                        if (!hasActiveDate) {
                            TextButton(
                                onClick = onOpenDate,
                                modifier = Modifier.testTag("kader_new_date")
                            ) {
                                Text("Tanggal Baru")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S)
                ) {
                    TextButton(
                        onClick = onUpdateDate,
                        enabled = entries.isEmpty(),
                        modifier = Modifier.testTag("kader_update_date")
                    ) {
                        Text("Ubah Tanggal")
                    }
                    TextButton(
                        onClick = onAddWalkIn,
                        enabled = canAddWalkIn,
                        modifier = Modifier.testTag("kader_add_walkin")
                    ) {
                        Text("Tambah Walk-in")
                    }
                }

                if (entries.isNotEmpty()) {
                    Text(
                        text = "Tanggal terkunci karena sudah ada entri daftar hadir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (date.status == PosyanduStatus.CLOSED) {
            item {
                Text(
                    text = "Pendaftaran ditutup. Daftar bersifat baca-saja; " +
                        "buka kembali untuk melanjutkan pengukuran.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (date.date.isAfter(WitaDate.todayWita())) {
            item {
                Text(
                    text = "Tanggal posyandu belum tiba. Validasi dapat " +
                        "dilakukan, pengukuran menunggu hari pelaksanaan.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                modifier = Modifier.testTag("kader_search"),
                placeholder = "Cari nama orang tua atau anak"
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
                items(AttendanceFilter.entries) { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { onFilterChange(item) },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag("kader_filter_${item.name.lowercase()}")
                    )
                }
            }
        }

        when (attendanceState) {
            is UiState.Loading -> item { LoadingState() }

            is UiState.Error -> item {
                ErrorState(
                    message = attendanceState.message,
                    onRetry = onRetry
                )
            }

            else -> {
                if (groups.isEmpty()) {
                    item {
                        EmptyState(
                            title = if (entries.isEmpty()) {
                                "Belum ada anak terdaftar."
                            } else {
                                "Tidak ada data yang cocok."
                            },
                            description = if (entries.isEmpty()) {
                                "Minta orang tua mendaftar atau tambahkan walk-in."
                            } else {
                                "Ubah kata kunci atau filter status."
                            }
                        )
                    }
                }

                groups.forEachIndexed { groupIndex, (parentName, parentEntries) ->
                    item(key = "parent-$groupIndex-$parentName") {
                        Text(
                            text = parentName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = Spacing.S)
                        )
                    }
                    items(parentEntries, key = { "entry-${it.id}" }) { entry ->
                        KaderAttendanceCard(
                            entry = entry,
                            date = date,
                            today = WitaDate.todayWita(),
                            onMeasure = { onMeasure(entry) },
                            onValidate = { onValidate(entry) },
                            onViewResult = { onViewResult(entry.childId) },
                            onCancel = { onCancelEntry(entry) },
                            onReregister = { onReregister(entry) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceSummaryStrip(summary: AttendanceSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.Medium),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.Card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.M),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SummaryItem(
                label = "Terdaftar",
                value = summary.active,
                testTag = "kader_summary_active"
            )
            SummaryItem(
                label = "Belum ukur",
                value = summary.registered,
                testTag = "kader_summary_registered"
            )
            SummaryItem(
                label = "Sudah ukur",
                value = summary.measured,
                testTag = "kader_summary_measured"
            )
            SummaryItem(
                label = "Validasi",
                value = summary.needValidation,
                testTag = "kader_summary_validation"
            )
        }
    }
}

@Composable
private fun SummaryItem(label: String, value: Int, testTag: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag(testTag)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun KaderAttendanceCard(
    entry: AttendanceEntry,
    date: PosyanduDate,
    today: java.time.LocalDate,
    onMeasure: () -> Unit,
    onValidate: () -> Unit,
    onViewResult: () -> Unit,
    onCancel: () -> Unit,
    onReregister: () -> Unit,
) {
    val child = entry.child
    val canMeasureNow = date.status == PosyanduStatus.OPEN && !date.date.isAfter(today)
    val isVerified = child?.validationStatus == ValidationStatus.VERIFIED
    val canCancel = PosyanduRules.canCancel(
        entry = entry,
        isKader = true,
        date = date
    ).isAllowed

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kader_entry_${entry.id}"),
        shape = RoundedCornerShape(Radius.Medium),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.Card)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.M),
            verticalArrangement = Arrangement.spacedBy(Spacing.S)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.XS)
                ) {
                    Text(
                        text = child?.name ?: "Anak #${entry.childId}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = WitaDate.formatAge(child?.birth),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AttendanceStatusChip(status = entry.status)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                child?.let { ValidationStatusChip(status = it.validationStatus) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canCancel) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("kader_cancel_${entry.id}")
                    ) {
                        Text("Batalkan")
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                when {
                    entry.status == AttendanceStatus.CANCELED -> {
                        TextButton(
                            onClick = onReregister,
                            enabled = canMeasureNow,
                            modifier = Modifier.testTag("kader_reregister_${entry.id}")
                        ) {
                            Text("Daftarkan Ulang")
                        }
                    }

                    entry.status == AttendanceStatus.MEASURED -> {
                        if (canMeasureNow) {
                            ButtonCustom(
                                label = "Koreksi",
                                modifier = Modifier.testTag("kader_correct_${entry.id}"),
                                onClick = onMeasure
                            )
                            TextButton(
                                onClick = onViewResult,
                                modifier = Modifier.testTag("kader_result_${entry.id}")
                            ) {
                                Text("Lihat Hasil")
                            }
                        } else {
                            ButtonCustom(
                                label = "Lihat Hasil",
                                modifier = Modifier.testTag("kader_result_${entry.id}"),
                                onClick = onViewResult
                            )
                        }
                    }

                    !isVerified -> {
                        ButtonCustom(
                            label = if (canMeasureNow) {
                                "Validasi & Ukur"
                            } else {
                                "Validasi"
                            },
                            modifier = Modifier.testTag("kader_validate_${entry.id}"),
                            onClick = onValidate,
                            enabled = child != null
                        )
                    }

                    canMeasureNow -> {
                        ButtonCustom(
                            label = "Ukur",
                            modifier = Modifier.testTag("kader_measure_${entry.id}"),
                            onClick = onMeasure
                        )
                    }

                    else -> {
                        Text(
                            text = if (date.status == PosyanduStatus.CLOSED) {
                                "Pendaftaran ditutup"
                            } else {
                                "Belum bisa diukur"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
