package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.co.raihan.smartgrowth.R
import id.co.raihan.smartgrowth.data.utils.ParentAvatar
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme

@Composable
fun HeaderParent(
    onClickNotification: () -> Unit = {},
    name: String,
    avatar: ParentAvatar = ParentAvatar.NEUTRAL,
    onClickProfile: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "Selamat datang, ${name}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp
                ),
                color = Color.White
            )
            Text(
                text = "Jaga buah hati anda dari Stunting",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(color = Color.White, shape = RoundedCornerShape(12.dp))
                    .clickable(
                        onClick = {
                            onClickNotification()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.notification),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = Color.White,
                        shape = CircleShape
                    )
                    .clickable(
                        onClick = {
                            onClickProfile()
                        }
                    )
            ) {
                ParentAvatarImage(
                    avatar = avatar,
                    size = 32.dp
                )
            }
        }
    }
}

@Preview
@Composable
fun PreviewHeaderParent() {
    Innovillage6thTheme {
        HeaderParent(name = "kaco")
    }
}