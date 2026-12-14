package id.co.raihan.smartgrowth.ui.screen.family

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.model.ChildValidationFilter
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.data.model.filterChildren
import id.co.raihan.smartgrowth.data.utils.WitaDate
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.ButtonCustom
import id.co.raihan.smartgrowth.ui.components.EmptyState
import id.co.raihan.smartgrowth.ui.components.ErrorState
import id.co.raihan.smartgrowth.ui.components.LoadingState
import id.co.raihan.smartgrowth.ui.components.SearchField
import id.co.raihan.smartgrowth.ui.components.ValidationStatusChip
import id.co.raihan.smartgrowth.ui.screen.attendance.ValidateChildDialog
import id.co.raihan.smartgrowth.ui.theme.Elevation
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.viewmodel.PosyanduViewModel

/**
 * Layar Kader untuk melihat seluruh profil anak dan memvalidasi identitas.
 *
 * Validasi dipisahkan dari Daftar Hadir Posyandu: daftar hadir hanya mengurus
 * pendaftaran dan pengukuran, sedangkan status identitas anak dikelola di sini.
 */
@Composable
fun ChildrenListScreen(
    navController: NavController,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val viewModel: PosyanduViewModel = viewModel()

    val childrenState by viewModel.childrenState.collectAsState()
    val actionState by viewModel.actionState.collectAsState()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ChildValidationFilter.ALL) }
    var validationTarget by remember { mutableStateOf<ChildSummary?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadChildren()
    }

    LaunchedEffect(actionState) {
        when (val state = actionState) {
            is UiState.Success -> {
                Toast.makeText(context, state.data, Toast.LENGTH_SHORT).show()
                validationTarget = null
                viewModel.clearAction()
            }

            is UiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.clearAction()
            }

            else -> Unit
        }
    }

    val allChildren = (childrenState as? UiState.Success)?.data.orEmpty()
    val filteredChildren = remember(allChildren, query, filter) {
        filterChildren(allChildren, query, filter)
    }
    val needValidation = allChildren.count {
        it.validationStatus != ValidationStatus.VERIFIED
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        AppTopBar(
            title = "Daftar Profil Anak",
            showBack = true,
            onBackClick = { navController.popBackStack() }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("children_list"),
            contentPadding = PaddingValues(
                start = Spacing.XL,
                end = Spacing.XL,
                top = Spacing.L,
                bottom = Spacing.XXL
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.M)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${allChildren.size} anak terdaftar",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (needValidation == 0) {
                                "Semua profil sudah divalidasi."
                            } else {
                                "$needValidation anak perlu validasi."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { navController.navigate("add-children") },
                        modifier = Modifier.testTag("children_add")
                    ) {
                        Text("+ Tambah Profil Anak")
                    }
                }
            }

            item {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    modifier = Modifier.testTag("children_search"),
                    placeholder = "Cari nama anak atau orang tua"
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
                    items(ChildValidationFilter.entries) { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) },
                            modifier = Modifier.testTag(
                                "children_filter_${item.name.lowercase()}"
                            )
                        )
                    }
                }
            }

            when (childrenState) {
                is UiState.Loading -> item { LoadingState() }

                is UiState.Error -> item {
                    ErrorState(
                        message = (childrenState as UiState.Error).message,
                        onRetry = { viewModel.loadChildren() }
                    )
                }

                else -> {
                    if (filteredChildren.isEmpty()) {
                        item {
                            EmptyState(
                                title = if (allChildren.isEmpty()) {
                                    "Belum ada profil anak."
                                } else {
                                    "Tidak ada anak yang cocok."
                                },
                                description = if (allChildren.isEmpty()) {
                                    "Tambahkan profil anak atau minta orang tua " +
                                        "mendaftarkan anak dari akunnya."
                                } else {
                                    "Ubah kata kunci atau filter status."
                                }
                            )
                        }
                    }

                    items(filteredChildren, key = { it.id }) { child ->
                        ChildProfileCard(
                            child = child,
                            onOpenProfile = {
                                navController.navigate("profile-children/${child.id}")
                            },
                            onValidate = { validationTarget = child }
                        )
                    }
                }
            }
        }
    }

    validationTarget?.let { child ->
        ValidateChildDialog(
            childId = child.id,
            initialName = child.name,
            initialNik = child.nik,
            initialGender = child.gender,
            initialBirth = child.birth,
            validationStatus = child.validationStatus,
            isSubmitting = actionState is UiState.Loading,
            onDismiss = {
                if (actionState !is UiState.Loading) {
                    validationTarget = null
                }
            },
            onVerify = { name, nik, gender, birth ->
                viewModel.verifyChild(
                    childId = child.id,
                    name = name,
                    nik = nik,
                    gender = gender,
                    birth = birth
                )
            },
            onReject = { note ->
                viewModel.rejectChild(childId = child.id, note = note)
            }
        )
    }
}

@Composable
private fun ChildProfileCard(
    child: ChildSummary,
    onOpenProfile: () -> Unit,
    onValidate: () -> Unit,
) {
    val details = listOfNotNull(
        WitaDate.formatAge(child.birth).takeUnless { it == "-" },
        child.parentName?.takeUnless { it.isBlank() }?.let { "Orang tua: $it" }
    ).joinToString(" · ").ifBlank { "Usia belum diisi" }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .testTag("children_card_${child.id}"),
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
                        text = details,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ValidationStatusChip(status = child.validationStatus)
            }

            if (
                child.validationStatus == ValidationStatus.REJECTED &&
                !child.verificationNote.isNullOrBlank()
            ) {
                Text(
                    text = "Catatan: ${child.verificationNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.testTag("children_profile_${child.id}")
                ) {
                    Text("Lihat Profil")
                }

                Spacer(modifier = Modifier.weight(1f))

                if (child.validationStatus != ValidationStatus.VERIFIED) {
                    ButtonCustom(
                        label = "Validasi",
                        modifier = Modifier.testTag("children_validate_${child.id}"),
                        onClick = onValidate
                    )
                }
            }
        }
    }
}
