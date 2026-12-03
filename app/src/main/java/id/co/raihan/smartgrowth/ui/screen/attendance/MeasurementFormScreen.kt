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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.utils.WitaDate
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.ButtonCustom
import id.co.raihan.smartgrowth.ui.components.ErrorState
import id.co.raihan.smartgrowth.ui.components.LoadingState
import id.co.raihan.smartgrowth.ui.components.TextFieldCustom
import id.co.raihan.smartgrowth.ui.theme.Elevation
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.theme.SuccessContainer
import id.co.raihan.smartgrowth.ui.theme.Success
import id.co.raihan.smartgrowth.ui.viewmodel.MeasurementFormState
import id.co.raihan.smartgrowth.ui.viewmodel.MeasurementViewModel
import java.time.LocalDate

/**
 * KDR-06/KDR-07/KDR-10: form pengukuran manual yang hanya dibuka dari entri
 * daftar hadir. Tidak ada pencarian anak, input tanggal, atau opsi alat.
 */
@Composable
fun MeasurementFormScreen(
    navController: NavController,
    dateIso: String,
    childId: Int,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val viewModel: MeasurementViewModel = viewModel()

    val date = WitaDate.parse(dateIso)
    val childState by viewModel.childState.collectAsState()
    val formState by viewModel.formState.collectAsState()
    val saveState by viewModel.saveState.collectAsState()

    LaunchedEffect(dateIso, childId) {
        if (date != null) viewModel.load(date, childId)
    }

    LaunchedEffect(saveState) {
        when (val state = saveState) {
            is UiState.Success -> {
                Toast.makeText(
                    context,
                    "Pengukuran tersimpan.",
                    Toast.LENGTH_SHORT
                ).show()
                navController.popBackStack()
            }

            is UiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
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
            title = "Ukur Anak",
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

        when (val state = childState) {
            is UiState.Loading -> LoadingState()

            is UiState.Error -> ErrorState(
                message = state.message,
                onRetry = { viewModel.loadChild(childId) }
            )

            is UiState.Success -> MeasurementContent(
                child = state.data,
                date = date,
                form = formState,
                isSaving = saveState is UiState.Loading,
                onWeightChange = viewModel::onWeightChange,
                onHeightChange = viewModel::onHeightChange,
                onHeadChange = viewModel::onHeadChange,
                onArmChange = viewModel::onArmChange,
                onSave = { viewModel.save(date, childId) }
            )

            is UiState.Empty -> LoadingState()
        }
    }
}

@Composable
internal fun MeasurementContent(
    child: ChildSummary,
    date: LocalDate,
    form: MeasurementFormState,
    isSaving: Boolean,
    onWeightChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onHeadChange: (String) -> Unit,
    onArmChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    val isFormEnabled = !isSaving && !form.isLoadingExisting

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("measurement_list"),
        contentPadding = PaddingValues(
            start = Spacing.XL,
            end = Spacing.XL,
            top = Spacing.L,
            bottom = Spacing.XXL
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.M)
    ) {
        item {
            ChildIdentityCard(child = child, isCorrection = form.isCorrection)
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Radius.Medium),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = Elevation.Card
                )
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.L),
                    verticalArrangement = Arrangement.spacedBy(Spacing.M)
                ) {
                    Text(
                        text = if (form.isCorrection) {
                            "Koreksi Pengukuran"
                        } else {
                            "Hasil Pengukuran"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Tanggal: ${WitaDate.formatWithDay(date)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (form.isLoadingExisting) {
                        Text(
                            text = "Memuat pengukuran sebelumnya...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TextFieldCustom(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("measurement_weight"),
                        values = form.weightKg,
                        label = "Berat Badan (kg) *",
                        onValueChange = onWeightChange,
                        keyboardType = KeyboardType.Decimal,
                        enabled = isFormEnabled
                    )
                    TextFieldCustom(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("measurement_height"),
                        values = form.heightCm,
                        label = "Tinggi Badan (cm) *",
                        onValueChange = onHeightChange,
                        keyboardType = KeyboardType.Decimal,
                        enabled = isFormEnabled
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.M)) {
                        TextFieldCustom(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("measurement_head"),
                            values = form.headCm,
                            label = "Lingkar Kepala",
                            onValueChange = onHeadChange,
                            keyboardType = KeyboardType.Decimal,
                            enabled = isFormEnabled
                        )
                        TextFieldCustom(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("measurement_arm"),
                            values = form.armCm,
                            label = "LILA (cm)",
                            onValueChange = onArmChange,
                            keyboardType = KeyboardType.Decimal,
                            enabled = isFormEnabled
                        )
                    }

                    form.error?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    ButtonCustom(
                        label = if (isSaving) {
                            "Menyimpan..."
                        } else if (form.isCorrection) {
                            "Simpan Koreksi"
                        } else {
                            "Simpan Pengukuran"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("measurement_save"),
                        onClick = onSave,
                        enabled = isFormEnabled
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Radius.Medium),
                colors = CardDefaults.cardColors(containerColor = SuccessContainer)
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.L),
                    verticalArrangement = Arrangement.spacedBy(Spacing.XS)
                ) {
                    Text(
                        text = "Metode manual",
                        style = MaterialTheme.typography.labelMedium,
                        color = Success
                    )
                    Text(
                        text = "Input alat ukur otomatis baru tersedia pada fase 2. " +
                            "Pengukuran ini langsung masuk ke statistik dan " +
                            "riwayat orang tua setelah disimpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ChildIdentityCard(
    child: ChildSummary,
    isCorrection: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.Medium),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(Spacing.L),
            verticalArrangement = Arrangement.spacedBy(Spacing.XS)
        ) {
            Text(
                text = child.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = listOfNotNull(
                    WitaDate.formatAge(child.birth),
                    child.parentName?.let { "Orang tua: $it" }
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isCorrection) {
                Text(
                    text = "Sudah ada pengukuran pada tanggal ini. " +
                        "Menyimpan akan memperbarui data yang sama.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
