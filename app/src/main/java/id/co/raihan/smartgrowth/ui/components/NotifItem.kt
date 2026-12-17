package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.co.raihan.smartgrowth.R
import id.co.raihan.smartgrowth.ui.theme.ErrorContainer
import id.co.raihan.smartgrowth.ui.theme.ErrorRed
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.PageBackground
import id.co.raihan.smartgrowth.ui.theme.Success
import id.co.raihan.smartgrowth.ui.theme.SuccessContainer
import id.co.raihan.smartgrowth.ui.theme.Warning
import id.co.raihan.smartgrowth.ui.theme.WarningContainer

@Composable
fun NotifItem(
    title: String,
    desc: String,
    time: String,
    color: Color,
    tintIcon: Color,
    painter: Painter
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusIndicator(
                painter = painter,
                color = color,
                tintIcon = tintIcon
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = time,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFAF7F8)
@Composable
fun PreviewNotifItem() {
    Innovillage6thTheme {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NotifItem(
                title = "Berhasil",
                desc = "membuat akun 'A.Ulfa Tenripada'",
                time = "14:39",
                color = SuccessContainer,
                tintIcon = Success,
                painter = painterResource(R.drawable.done)
            )
            NotifItem(
                title = "Gagal",
                desc = "membuat akun 'A.Ulfa Tenripada'",
                time = "14:39",
                color = ErrorContainer,
                tintIcon = ErrorRed,
                painter = painterResource(R.drawable.close)
            )
            NotifItem(
                title = "Jadwal",
                desc = "Waktu Pengukuran akan tiba Besok! Jangan lupa datang ya bu'",
                time = "14:39",
                color = WarningContainer,
                tintIcon = Warning,
                painter = painterResource(R.drawable.calendar)
            )
        }
    }
}
