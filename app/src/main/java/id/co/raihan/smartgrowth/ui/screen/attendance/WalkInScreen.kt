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
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.data.utils.WitaDate
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.AttendanceStatusChip
import id.co.raihan.smartgrowth.ui.components.ButtonCustom
import id.co.raihan.smartgrowth.ui.components.EmptyState
import id.co.raihan.smartgrowth.ui.components.ErrorState
import id.co.raihan.smartgrowth.ui.components.LoadingState
import id.co.raihan.smartgrowth.ui.components.SearchField
import id.co.raihan.smartgrowth.ui.components.ValidationStatusChip
import id.co.raihan.smartgrowth.ui.theme.Elevation
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.viewmodel.PosyanduViewModel

/**
 * KDR-08: kader menambahkan anak yang datang tanpa terdaftar.
 *
 * Entri daftar hadir selalu dibuat lebih dulu lewat `add_walk_in`. Setelah
 * berhasil, anak terverifikasi langsung dibawa ke form ukur; anak yang masih
 * `pending` dikembalikan ke daftar untuk divalidasi.
 */
@Composable
fun WalkInScreen(
    navController: NavController,
    dateIso: String,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val viewModel: PosyanduViewModel = viewModel()
    val date = WitaDate.parse(dateIso)

    val childrenState by viewModel.childrenState.collectAsState()
    val attendanceState by viewModel.attendanceState.collectAsState()
    val actionState by viewModel.actionState.collectAsState()

    var query by remember { mutableStateOf("") }
    var pendingChild by remember { mutableStateOf<ChildSummary?>(null) }

    val entries = (attendanceState as? UiState.Success)?.data.orEmpty()
    val entryByChild = remember(entries) { entries.associateBy { it.childId } }
    val children = (childrenState as? UiState.Success)?.data.orEmpty()
    val available = remember(children, entryByChild, query) {
        children.filter { child ->
            val entry = entryByChild[child.id]
            val alreadyActive = entry?.status == AttendanceStatus.REGISTERED ||
                entry?.status == AttendanceStatus.MEASURED
            val matches = query.isBlank() ||
                child.name.contains(query, ignoreCase = true) ||
                child.parentName?.contains(query, ignoreCase = true) == true
            !alreadyActive && matches
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadChildren()
        if (date != null) viewModel.loadAttendance(date)
    }

    LaunchedEffect(actionState) {
        when (val state = actionState) {
            is UiState.Success -> {
                Toast.makeText(context, state.data, Toast.LENGTH_SHORT).show()
                val child = pendingChild
                pendingChild = null
                viewModel.clearAction()

                if (child != null) {
                    if (child.validationStatus == ValidationStatus.VERIFIED && date != null) {
                        navController.navigate(
                            "measure_attendance/${WitaDate.toIso(date)}/${child.id}"
                        ) {
                            popUpTo("walk_in/{date}") { inclusive = true }
                        }
                    } else {
                        navController.popBackStack()
                    }
                }
            }

            is UiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                pendingChild = null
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
            title = "Tambah Walk-in",
            showBack = true,
            onBackClick = { navController.popBackStack() }
        )

        if (date == null) {
            ErrorState(
                message = "Tanggal posyandu tidak valid.",
                onRetry = { navController.popBackStack() }
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.XL,
                end = Spacing.XL,
                top = Spacing.L,
                bottom = Spacing.XXL
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.M)
        ) {
            item {
                Text(
                    text = "Walk-in untuk ${WitaDate.formatWithDay(date)}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Cari nama orang tua atau anak, lalu pilih anak. " +
                        "Sistem membuat entri daftar hadir sebelum pengukuran.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.XS)
                )
            }

            item {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Cari nama orang tua atau anak"
                )
            }

            when {
                childrenState is UiState.Loading || attendanceState is UiState.Loading ->
                    item { LoadingState() }

                childrenState is UiState.Error -> item {
                    ErrorState(
                        message = (childrenState as UiState.Error).message,
                        onRetry = { viewModel.loadChildren() }
                    )
                }

                attendanceState is UiState.Error -> item {
                    ErrorState(
                        message = (attendanceState as UiState.Error).message,
                        onRetry = { viewModel.loadAttendance(date) }
                    )
                }

                available.isEmpty() -> item {
                    EmptyState(
                        title = if (children.isEmpty()) {
                            "Belum ada data anak."
                        } else {
                            "Tidak ada anak yang dapat di-walk-in."
                        },
                        description = if (children.isEmpty()) {
                            "Tambahkan profil anak terlebih dahulu."
                        } else {
                            "Semua anak sudah terdaftar pada tanggal ini atau " +
                                "tidak cocok dengan pencarian."
                        }
                    )
                }

                else -> items(available, key = { it.id }) { child ->
                    WalkInChildCard(
                        child = child,
                        entryStatus = entryByChild[child.id]?.status,
                        isSubmitting = pendingChild?.id == child.id &&
                            actionState is UiState.Loading,
                        enabled = actionState !is UiState.Loading,
                        onClick = {
                            pendingChild = child
                            viewModel.addWalkIn(date, child.id)
                        }
                    )
                }
            }

            item {
                TextButton(
                    onClick = { navController.navigate("add-children") },
                    enabled = actionState !is UiState.Loading
                ) {
                    Text("Anak belum ada? Tambah profil anak")
                }
            }
        }
    }
}

@Composable
internal fun WalkInChildCard(
    child: ChildSummary,
    entryStatus: AttendanceStatus?,
    isSubmitting: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("walkin_child_${child.id}"),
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
                        text = child.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = listOfNotNull(
                            WitaDate.formatAge(child.birth),
                            child.parentName?.let { "Orang tua: $it" }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ValidationStatusChip(status = child.validationStatus)
            }

            if (entryStatus == AttendanceStatus.CANCELED) {
                AttendanceStatusChip(status = entryStatus)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                ButtonCustom(
                    label = if (isSubmitting) "Menambahkan..." else "Tambahkan",
                    modifier = Modifier.testTag("walkin_add_${child.id}"),
                    onClick = onClick,
                    enabled = enabled
                )
            }
        }
    }
}
