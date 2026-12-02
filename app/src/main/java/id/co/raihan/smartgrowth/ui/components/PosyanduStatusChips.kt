package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.ui.theme.ErrorContainer
import id.co.raihan.smartgrowth.ui.theme.ErrorRed
import id.co.raihan.smartgrowth.ui.theme.NeutralContainer
import id.co.raihan.smartgrowth.ui.theme.NeutralText
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.theme.Success
import id.co.raihan.smartgrowth.ui.theme.SuccessContainer
import id.co.raihan.smartgrowth.ui.theme.Warning
import id.co.raihan.smartgrowth.ui.theme.WarningContainer

private data class ChipColors(
    val container: Color,
    val content: Color,
)

@Composable
fun AttendanceStatusChip(
    status: AttendanceStatus,
    modifier: Modifier = Modifier,
) {
    val colors = when (status) {
        AttendanceStatus.REGISTERED -> ChipColors(WarningContainer, Warning)
        AttendanceStatus.MEASURED -> ChipColors(SuccessContainer, Success)
        AttendanceStatus.CANCELED -> ChipColors(ErrorContainer, ErrorRed)
        AttendanceStatus.UNKNOWN -> ChipColors(NeutralContainer, NeutralText)
    }

    StatusChip(
        label = status.label,
        colors = colors,
        modifier = modifier
    )
}

@Composable
fun ValidationStatusChip(
    status: ValidationStatus,
    modifier: Modifier = Modifier,
) {
    val colors = when (status) {
        ValidationStatus.VERIFIED -> ChipColors(SuccessContainer, Success)
        ValidationStatus.PENDING -> ChipColors(WarningContainer, Warning)
        ValidationStatus.REJECTED -> ChipColors(ErrorContainer, ErrorRed)
        ValidationStatus.UNKNOWN -> ChipColors(NeutralContainer, NeutralText)
    }

    StatusChip(
        label = status.label,
        colors = colors,
        modifier = modifier
    )
}

@Composable
private fun StatusChip(
    label: String,
    colors: ChipColors,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Radius.Small),
        color = colors.container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.S, vertical = Spacing.XS),
            horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(colors.content, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.content
            )
        }
    }
}
