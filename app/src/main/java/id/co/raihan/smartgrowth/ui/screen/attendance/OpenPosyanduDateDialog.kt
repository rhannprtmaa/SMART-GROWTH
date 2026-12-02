package id.co.raihan.smartgrowth.ui.screen.attendance

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import id.co.raihan.smartgrowth.data.utils.WitaDate
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Dialog buka/ubah tanggal Posyandu.
 *
 * Tanggal lampau ditolak di UI; RPC tetap memeriksa ulang, termasuk aturan
 * hanya satu tanggal `open` dan tidak ada entri saat tanggal diubah.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenPosyanduDateDialog(
    title: String,
    confirmLabel: String,
    initialDate: LocalDate = WitaDate.todayWita(),
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val today = remember { WitaDate.todayWita() }
    val initialMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis
    )
    val selectedDate = datePickerState.selectedDateMillis?.let(WitaDate::fromPickerMillis)
    val isPast = selectedDate != null && selectedDate.isBefore(today)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { selectedDate?.let(onConfirm) },
                enabled = selectedDate != null && !isPast
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    ) {
        DatePicker(
            state = datePickerState,
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        )
        if (isPast) {
            Text(
                text = "Tanggal posyandu tidak boleh di masa lalu.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
