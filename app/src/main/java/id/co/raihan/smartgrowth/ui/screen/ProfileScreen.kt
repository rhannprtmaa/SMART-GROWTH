package id.co.raihan.smartgrowth.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import id.co.raihan.smartgrowth.data.utils.ParentAvatar
import id.co.raihan.smartgrowth.data.utils.ProfileAvatarStore
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.CardAccount
import id.co.raihan.smartgrowth.ui.components.CardSupport
import id.co.raihan.smartgrowth.ui.components.ParentAvatarImage
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.viewmodel.AuthViewModel

@Composable
fun ProfileScreen(
    navController: NavController,
    paddingValues: PaddingValues,
    authViewModel: AuthViewModel
) {
    val userId by authViewModel.useId.collectAsState()
    val context = LocalContext.current

    var selectedAvatar by remember { mutableStateOf(ParentAvatar.NEUTRAL) }
    var showAvatarDialog by remember { mutableStateOf(false) }

    LaunchedEffect(userId) {
        selectedAvatar = ProfileAvatarStore.get(context, userId)
    }

    if (showAvatarDialog) {
        AvatarPickerDialog(
            selected = selectedAvatar,
            onSelect = { avatar ->
                selectedAvatar = avatar
                ProfileAvatarStore.set(context, userId, avatar)
                showAvatarDialog = false
            },
            onDismiss = { showAvatarDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
    ) {
        AppTopBar(
            title = "Profile",
            showBack = false
        )
        Spacer(Modifier.height(24.dp))
        ElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondary
            ),
            shape = RoundedCornerShape(Radius.Medium),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 8.dp
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showAvatarDialog = true }
                ) {
                    ParentAvatarImage(
                        avatar = selectedAvatar,
                        size = 100.dp
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = (-4).dp, y = (-4).dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Ganti foto profil",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.S))
                Text(
                    text = "Ketuk foto untuk mengganti avatar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondary
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        CardAccount(
            id = userId,
            navController = navController
        )
        Spacer(Modifier.height(12.dp))
        CardSupport(navController)
        Spacer(Modifier.weight(1F))
        OutlinedButton(
            onClick = {
                authViewModel.logout()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                width = 1.dp,
                color = Color.Red
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = Color.Red
            ),
            contentPadding = PaddingValues(vertical = 14.dp)
        ) {
            Text(
                text = "Logout",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.Red,
            )
        }
    }
}

@Composable
private fun AvatarPickerDialog(
    selected: ParentAvatar,
    onSelect: (ParentAvatar) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Spacing.L),
        title = {
            Text(
                text = "Pilih Foto Profil",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.M)
            ) {
                Text(
                    text = "Pilih salah satu avatar chibi favorit Anda. Pilihan tersimpan di perangkat ini untuk akun Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.S)
                ) {
                    ParentAvatar.entries.chunked(3).forEach { rowAvatars ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowAvatars.forEach { avatar ->
                                AvatarOption(
                                    avatar = avatar,
                                    label = avatar.label,
                                    selected = selected,
                                    onSelect = onSelect
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Tutup",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    )
}

@Composable
private fun AvatarOption(
    avatar: ParentAvatar,
    label: String,
    selected: ParentAvatar,
    onSelect: (ParentAvatar) -> Unit
) {
    val isSelected = avatar == selected
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.Medium))
            .clickable { onSelect(avatar) }
            .padding(Spacing.XS)
    ) {
        Box(
            modifier = Modifier
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = CircleShape
                )
                .padding(3.dp)
        ) {
            ParentAvatarImage(
                avatar = avatar,
                size = 56.dp
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewSettingScreen() {
    Innovillage6thTheme {
        ProfileScreen(
            navController = rememberNavController(),
            paddingValues = PaddingValues(),
            authViewModel = viewModel()
        )
    }
}
