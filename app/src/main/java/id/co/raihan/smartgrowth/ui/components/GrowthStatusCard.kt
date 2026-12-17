package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.co.raihan.smartgrowth.data.health.HazCategory
import id.co.raihan.smartgrowth.data.health.HazClassification
import id.co.raihan.smartgrowth.ui.theme.ChartZoneTall
import id.co.raihan.smartgrowth.ui.theme.ChartZoneTallBorder
import id.co.raihan.smartgrowth.ui.theme.ErrorContainer
import id.co.raihan.smartgrowth.ui.theme.ErrorRed
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.NeutralContainer
import id.co.raihan.smartgrowth.ui.theme.NeutralText
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Success
import id.co.raihan.smartgrowth.ui.theme.SuccessContainer
import id.co.raihan.smartgrowth.ui.theme.TextSecondary
import id.co.raihan.smartgrowth.ui.theme.Warning
import id.co.raihan.smartgrowth.ui.theme.WarningContainer

private data class GrowthStatusColors(
    val container: Color,
    val accent: Color
)

private fun growthStatusColors(statusColor: Color): GrowthStatusColors = when (statusColor) {
    Color.Red -> GrowthStatusColors(ErrorContainer, ErrorRed)
    Color(0xFFFF9800), Color(0xFFFFC107) -> GrowthStatusColors(WarningContainer, Warning)
    Color(0xFF2E7D32) -> GrowthStatusColors(SuccessContainer, Success)
    Color(0xFF1976D2) -> GrowthStatusColors(ChartZoneTall, ChartZoneTallBorder)
    else -> GrowthStatusColors(NeutralContainer, NeutralText)
}

/**
 * Kartu status pertumbuhan yang dipakai di layar Statistik.
 * Dipisahkan agar bisa dipreview dan diuji tanpa ViewModel/Supabase.
 */
@Composable
fun GrowthStatusCard(
    status: GrowthStatus,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = growthStatusColors(status.color)

    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.Card),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        enabled = onClick != null,
        onClick = { onClick?.invoke() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            status.indicator?.let { indicator ->
                Text(
                    text = indicator,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = colors.container,
                        shape = RoundedCornerShape(Radius.Medium)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(color = colors.accent, shape = CircleShape)
                )
                Text(
                    text = status.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )
            }
            Text(
                text = status.description,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = TextSecondary
            )
            if (onClick != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Lihat rekomendasi gizi",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 480)
@Composable
private fun PreviewHazStatusCard() {
    Innovillage6thTheme {
        GrowthStatusCard(
            status = growthStatusFromHaz(
                HazClassification(
                    zScore = -2.34,
                    category = HazCategory.STUNTED
                )
            ),
            modifier = Modifier.padding(20.dp),
            onClick = {}
        )
    }
}
