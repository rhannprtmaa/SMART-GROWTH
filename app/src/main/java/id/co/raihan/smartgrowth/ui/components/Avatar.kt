package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.co.raihan.smartgrowth.R
import id.co.raihan.smartgrowth.data.utils.ParentAvatar
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.Spacing

/**
 * Avatar template balita berdasarkan jenis kelamin (L = laki-laki, P = perempuan).
 * Bila jenis kelamin belum diketahui, tampil avatar anak netral.
 */
@Composable
fun ChildAvatar(
    gender: String?,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val genderKey = gender?.trim()?.uppercase()
    val avatarRes = when (genderKey) {
        "L" -> R.drawable.avatar_child_boy
        "P" -> R.drawable.avatar_child_girl
        else -> R.drawable.avatar_child_neutral
    }
    val description = when (genderKey) {
        "L" -> "Avatar anak laki-laki"
        "P" -> "Avatar anak perempuan"
        else -> "Avatar anak"
    }

    Image(
        painter = painterResource(avatarRes),
        contentDescription = description,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    )
}

@Composable
fun ParentAvatarImage(
    avatar: ParentAvatar,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val avatarRes = when (avatar) {
        ParentAvatar.MALE -> R.drawable.avatar_parent_male
        ParentAvatar.FEMALE -> R.drawable.avatar_parent_female
        ParentAvatar.NEUTRAL -> R.drawable.avatar_parent_neutral
        ParentAvatar.IBU_HIJAB_PINK -> R.drawable.avatar_parent_ibu_hijab_pink
        ParentAvatar.IBU_HIJAB_CREAM -> R.drawable.avatar_parent_ibu_hijab_cream
        ParentAvatar.AYAH_PECI -> R.drawable.avatar_parent_ayah_peci
        ParentAvatar.AYAH_KACAMATA -> R.drawable.avatar_parent_ayah_kacamata
        ParentAvatar.IBU_KUNCIR -> R.drawable.avatar_parent_ibu_kuncir
        ParentAvatar.IBU_KACAMATA -> R.drawable.avatar_parent_ibu_kacamata
        ParentAvatar.AYAH_KUMIS -> R.drawable.avatar_parent_ayah_kumis
        ParentAvatar.NENEK -> R.drawable.avatar_parent_nenek
        ParentAvatar.KAKEK -> R.drawable.avatar_parent_kakek
    }
    Image(
        painter = painterResource(avatarRes),
        contentDescription = "Avatar profil ${avatar.label}",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFFAF7F8)
@Composable
fun PreviewAvatars() {
    Innovillage6thTheme {
        Column(
            modifier = Modifier.padding(Spacing.XL),
            verticalArrangement = Arrangement.spacedBy(Spacing.M)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.M)) {
                ChildAvatar(gender = "L", size = 72.dp)
                ChildAvatar(gender = "P", size = 72.dp)
                ChildAvatar(gender = null, size = 72.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
                ParentAvatar.entries.chunked(4).forEach { rowAvatars ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
                        rowAvatars.forEach { avatar ->
                            ParentAvatarImage(avatar, size = 56.dp)
                        }
                    }
                }
            }
        }
    }
}
