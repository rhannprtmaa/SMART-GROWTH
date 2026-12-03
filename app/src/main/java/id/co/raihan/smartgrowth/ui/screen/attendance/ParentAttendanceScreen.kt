package id.co.raihan.smartgrowth.ui.screen.attendance

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.data.model.PosyanduStatus
import id.co.raihan.smartgrowth.data.utils.PosyanduRules
import id.co.raihan.smartgrowth.data.utils.RuleResult
import id.co.raihan.smartgrowth.data.utils.WitaDate
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.AttendanceStatusChip
import id.co.raihan.smartgrowth.ui.components.ButtonCustom
import id.co.raihan.smartgrowth.ui.components.EmptyState
import id.co.raihan.smartgrowth.ui.components.ErrorState
import id.co.raihan.smartgrowth.ui.components.LoadingState
import id.co.raihan.smartgrowth.ui.components.PosyanduDateBanner
import id.co.raihan.smartgrowth.ui.components.ValidationStatusChip
import id.co.raihan.smartgrowth.ui.theme.Elevation
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.viewmodel.AuthViewModel
import id.co.raihan.smartgrowth.ui.viewmodel.PosyanduViewModel

/**
 * PAR-01..PAR-05: Parent mendaftarkan satu atau lebih anak ke tanggal yang
 * dibuka kader, melihat status per anak, dan membatalkan sebelum diukur.
 */
@Composable
fun ParentAttendanceScreen(
    navController: NavController,
    authViewModel: AuthViewModel,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val viewModel: PosyanduViewModel = viewModel()

    val activeState by viewModel.activeDateState.collectAsState()
    val latestState by viewModel.latestDateState.collectAsState()
    val childrenState by viewModel.childrenState.collectAsState()
    val attendanceState by viewModel.attendanceState.collectAsState()
    val actionState by viewModel.actionState.collectAsState()
    val userRole by authViewModel.userRole.collectAsState()

    var selectedIds by remember { mutableStateOf<Set<Int>>(emptySet()) }

    val activeDate = (activeState as? UiState.Success)?.data
    val latestDate = (latestState as? UiState.Success)?.data
    val displayDate = activeDate ?: latestDate
    val isReadOnly = activeDate == null
    val entries = (attendanceState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(Unit) {
        viewModel.loadActiveDate()
        viewModel.loadLatestDate()
        viewModel.loadChildren()
    }

    LaunchedEffect(displayDate?.id) {
        displayDate?.let { viewModel.loadAttendance(it.date) }
    }

    LaunchedEffect(entries) {
        selectedIds = entries
            .filter { it.status == AttendanceStatus.REGISTERED }
            .map { it.childId }
            .toSet()
    }

    LaunchedEffect(actionState) {
        when (val state = actionState) {
            is UiState.Success -> {
                Toast.makeText(context, state.data, Toast.LENGTH_SHORT).show()
                viewModel.clearAction()
            }

            is UiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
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

        if (userRole != null && userRole != "Parent") {
            ErrorState(
                message = "Halaman ini hanya untuk akun orang tua.",
                onRetry = { navController.popBackStack() }
            )
            return@Column
        }

        when {
            activeState is UiState.Loading && latestState is UiState.Loading ->
                LoadingState()

            activeState is UiState.Error && latestState is UiState.Error ->
                ErrorState(
                    message = (activeState as UiState.Error).message,
                    onRetry = { viewModel.loadActiveDate() }
                )

            else -> ParentAttendanceContent(
                date = displayDate,
                registrationDate = activeDate,
                isReadOnly = isReadOnly,
                childrenState = childrenState,
                entries = entries,
                selectedIds = selectedIds,
                onToggleChild = { childId ->
                    selectedIds = if (childId in selectedIds) {
                        selectedIds - childId
                    } else {
                        selectedIds + childId
                    }
                },
                onCancel = { childId ->
                    activeDate?.let { viewModel.cancelAttendance(it.date, childId) }
                },
                onRegister = {
                    activeDate?.let {
                        viewModel.registerAttendance(it.date, selectedIds.toList())
                    }
                },
                onViewResult = { childId ->
                    navController.navigate("detail_child/$childId")
                },
                onRetryChildren = { viewModel.loadChildren() }
            )
        }
    }
}

@Composable
internal fun ParentAttendanceContent(
    date: PosyanduDate?,
    registrationDate: PosyanduDate?,
    isReadOnly: Boolean,
    childrenState: UiState<List<ChildSummary>>,
    entries: List<AttendanceEntry>,
    selectedIds: Set<Int>,
    onToggleChild: (Int) -> Unit,
    onCancel: (Int) -> Unit,
    onRegister: () -> Unit,
    onViewResult: (Int) -> Unit,
    onRetryChildren: () -> Unit,
) {
    val entryByChild = remember(entries) { entries.associateBy { it.childId } }
    val children = (childrenState as? UiState.Success)?.data.orEmpty()
    val selectedChildren = children.filter { it.id in selectedIds }
    val measuredCount = selectedChildren.count {
        entryByChild[it.id]?.status == AttendanceStatus.MEASURED
    }
    val registrationCheck = PosyanduRules.checkRegistrationSelection(
        date = registrationDate,
        selectedCount = selectedIds.size,
        alreadyMeasuredCount = measuredCount
    )
    val canRegister = !isReadOnly && registrationCheck.isAllowed

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.XL)
            .testTag("parent_list"),
        contentPadding = PaddingValues(top = Spacing.L, bottom = Spacing.XXL),
        verticalArrangement = Arrangement.spacedBy(Spacing.M)
    ) {
        item {
            PosyanduDateBanner(
                date = date?.date,
                status = date?.status ?: PosyanduStatus.UNKNOWN,
                description = if (isReadOnly) {
                    "Riwayat terakhir yang Anda ikuti. Hanya dapat dilihat."
                } else {
                    "Pilih anak lalu daftarkan sebelum hari pelaksanaan."
                }
            )
        }

        if (date == null) {
            item {
                EmptyState(
                    title = "Belum ada tanggal posyandu yang dibuka kader.",
                    description = "Silakan cek kembali setelah kader membuka pendaftaran."
                )
            }
            return@LazyColumn
        }

        if (isReadOnly) {
            item {
                Text(
                    text = "Pendaftaran sedang tidak dibuka. Daftar ini hanya " +
                        "riwayat terakhir dan tidak dapat diubah.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!isReadOnly) {
            item {
                Text(
                    text = "Pilih anak yang akan dibawa",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Ini bukan nomor antrian. Kader melayani sesuai kondisi di lapangan.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.XS)
                )
            }
        }

        when (childrenState) {
            is UiState.Loading -> item { LoadingState() }

            is UiState.Error -> item {
                ErrorState(
                    message = childrenState.message,
                    onRetry = onRetryChildren
                )
            }

            is UiState.Empty -> item {
                EmptyState(
                    title = "Belum ada data anak.",
                    description = "Tambahkan profil anak terlebih dahulu dari menu keluarga."
                )
            }

            is UiState.Success -> items(children, key = { it.id }) { child ->
                ParentChildAttendanceCard(
                    child = child,
                    entry = entryByChild[child.id],
                    checked = child.id in selectedIds,
                    enabled = !isReadOnly &&
                        registrationDate?.status == PosyanduStatus.OPEN &&
                        entryByChild[child.id]?.status != AttendanceStatus.MEASURED,
                    onToggle = { onToggleChild(child.id) },
                    onCancel = { onCancel(child.id) },
                    onViewResult = { onViewResult(child.id) },
                    canCancel = PosyanduRules.canCancel(
                        entry = entryByChild[child.id],
                        isKader = false,
                        date = registrationDate
                    ).isAllowed
                )
            }
        }

        if (!isReadOnly) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
                    Text(
                        text = "${selectedIds.size} anak dipilih",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ButtonCustom(
                        label = "Daftarkan Anak",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_register"),
                        onClick = onRegister,
                        enabled = canRegister
                    )
                    if (!canRegister && registrationCheck is RuleResult.Blocked) {
                        Text(
                            text = registrationCheck.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentChildAttendanceCard(
    child: ChildSummary,
    entry: AttendanceEntry?,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onCancel: () -> Unit,
    onViewResult: () -> Unit,
    canCancel: Boolean,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_child_${child.id}"),
        shape = RoundedCornerShape(Radius.Medium),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.Card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.M),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.S)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                enabled = enabled,
                modifier = Modifier.testTag("parent_check_${child.id}")
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.XS)
            ) {
                Text(
                    text = child.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = WitaDate.formatAge(child.birth),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                    ValidationStatusChip(status = child.validationStatus)
                    entry?.let { AttendanceStatusChip(status = it.status) }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                if (entry?.status == AttendanceStatus.REGISTERED) {
                    TextButton(
                        onClick = onCancel,
                        enabled = canCancel,
                        modifier = Modifier.testTag("parent_cancel_${child.id}")
                    ) {
                        Text("Batalkan")
                    }
                }
                if (entry?.status == AttendanceStatus.MEASURED) {
                    TextButton(
                        onClick = onViewResult,
                        modifier = Modifier.testTag("parent_result_${child.id}")
                    ) {
                        Text("Lihat Hasil")
                    }
                }
            }
        }
    }
}
