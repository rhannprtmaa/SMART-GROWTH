package id.co.raihan.smartgrowth.ui.screen.attendance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.data.utils.NikRules
import id.co.raihan.smartgrowth.data.utils.WitaDate
import id.co.raihan.smartgrowth.ui.components.ButtonCustom
import id.co.raihan.smartgrowth.ui.components.GenderField
import id.co.raihan.smartgrowth.ui.components.TextFieldCustom
import id.co.raihan.smartgrowth.ui.components.TextFieldDateCustom
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.theme.Warning

/**
 * Kader memeriksa dan boleh mengoreksi identitas anak sebelum diverifikasi.
 *
 * Dialog dipakai dari layar Daftar Profil Anak. Verifikasi dan penolakan
 * memakai RPC. Dialog tidak menutup sendiri saat gagal; pesan error dari
 * ViewModel ditampilkan sebagai toast oleh layar.
 */
@Composable
fun ValidateChildDialog(
    childId: Int,
    initialName: String,
    initialNik: String?,
    initialGender: String?,
    initialBirth: java.time.LocalDate?,
    validationStatus: ValidationStatus,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onVerify: (
        name: String,
        nik: String?,
        gender: String?,
        birth: java.time.LocalDate?,
    ) -> Unit,
    onReject: (note: String) -> Unit,
) {
    var name by remember(childId) { mutableStateOf(initialName) }
    var nik by remember(childId) { mutableStateOf(initialNik.orEmpty()) }
    var gender by remember(childId) { mutableStateOf(initialGender.orEmpty()) }
    var birth by remember(childId) {
        mutableStateOf(initialBirth?.let(WitaDate::toIso).orEmpty())
    }
    var note by remember(childId) { mutableStateOf("") }
    var localError by remember(childId) { mutableStateOf<String?>(null) }

    val showNikError = nik.isNotEmpty() && !NikRules.isValid(nik)

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = "Validasi Data Anak",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.M)
            ) {
                Text(
                    text = "Periksa identitas anak sebelum pengukuran. " +
                        "Setelah terverifikasi, orang tua tidak dapat " +
                        "mengubah identitas tanpa kader.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (validationStatus == ValidationStatus.REJECTED) {
                    Text(
                        text = "Data sebelumnya ditolak. Perbaiki data lalu " +
                            "verifikasi kembali.",
                        style = MaterialTheme.typography.labelMedium,
                        color = Warning
                    )
                }

                TextFieldCustom(
                    modifier = Modifier.fillMaxWidth(),
                    values = name,
                    label = "Nama Anak",
                    onValueChange = {
                        name = it
                        localError = null
                    },
                    keyboardType = KeyboardType.Text,
                    singleLine = true
                )
                TextFieldCustom(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("validate_child_nik"),
                    values = nik,
                    label = "NIK (opsional)",
                    onValueChange = {
                        nik = it
                        localError = null
                    },
                    keyboardType = KeyboardType.Number,
                    singleLine = true,
                    isError = showNikError,
                    supportingText = if (showNikError) {
                        {
                            Text(
                                text = NikRules.ERROR_MESSAGE,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else null
                )
                GenderField(
                    selectedGender = gender,
                    onGenderSelected = { gender = it }
                )
                TextFieldDateCustom(
                    modifier = Modifier.fillMaxWidth(),
                    value = birth,
                    label = "Tanggal Lahir",
                    onDateSelected = { birth = it }
                )
                TextFieldCustom(
                    modifier = Modifier.fillMaxWidth(),
                    values = note,
                    label = "Catatan (wajib untuk menolak)",
                    onValueChange = {
                        note = it
                        localError = null
                    },
                    keyboardType = KeyboardType.Text,
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4
                )

                localError?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                TextButton(
                    onClick = {
                        if (note.isBlank()) {
                            localError = "Alasan penolakan wajib diisi."
                        } else {
                            onReject(note.trim())
                        }
                    },
                    enabled = !isSubmitting
                ) {
                    Text(
                        text = "Tolak Data",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            ButtonCustom(
                label = if (isSubmitting) "Menyimpan..." else "Validasi & Lanjut",
                modifier = Modifier.padding(horizontal = Spacing.S),
                onClick = {
                    if (name.isBlank()) {
                        localError = "Nama anak wajib diisi."
                    } else if (nik.isNotBlank() && !NikRules.isValid(nik)) {
                        localError = NikRules.ERROR_MESSAGE
                    } else {
                        onVerify(
                            name.trim(),
                            nik.trim().ifEmpty { null },
                            gender.trim().ifEmpty { null },
                            WitaDate.parse(birth)
                        )
                    }
                },
                enabled = !isSubmitting
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting
            ) {
                Text("Batal")
            }
        }
    )
}
