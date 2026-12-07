package id.co.raihan.smartgrowth.ui.screen.auth

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import id.co.raihan.smartgrowth.data.utils.PasswordRules
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.ButtonCustom
import id.co.raihan.smartgrowth.ui.components.TextFieldCustom
import id.co.raihan.smartgrowth.ui.viewmodel.AuthViewModel

@Composable
fun ChangePasswordScreen(
    navController: NavController,
    authViewModel: AuthViewModel,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    val changePasswordState by authViewModel.changePasswordState.collectAsState()
    val isLoading = changePasswordState is UiState.Loading

    val showNewPasswordError =
        newPassword.isNotEmpty() && newPassword.length < PasswordRules.MIN_LENGTH
    val showConfirmError =
        confirmPassword.isNotEmpty() && confirmPassword != newPassword

    LaunchedEffect(changePasswordState) {
        when (val state = changePasswordState) {
            is UiState.Success -> {
                Toast.makeText(context, state.data, Toast.LENGTH_SHORT).show()
                currentPassword = ""
                newPassword = ""
                confirmPassword = ""
                authViewModel.resetChangePasswordState()
                navController.popBackStack()
            }

            is UiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                authViewModel.resetChangePasswordState()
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
            title = "Ubah Password",
            onBackClick = {
                authViewModel.resetChangePasswordState()
                navController.popBackStack()
            }
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Ganti Password",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 28.sp,
                    lineHeight = 40.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Masukkan password saat ini, lalu password baru minimal " +
                    "${PasswordRules.MIN_LENGTH} karakter.",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Light,
                    lineHeight = 24.sp
                )
            )
            Spacer(Modifier.height(18.dp))
            TextFieldCustom(
                modifier = Modifier.fillMaxWidth(),
                values = currentPassword,
                label = "Password Saat Ini",
                onValueChange = { currentPassword = it },
                keyboardType = KeyboardType.Password,
                isPasswordField = true
            )
            TextFieldCustom(
                modifier = Modifier.fillMaxWidth(),
                values = newPassword,
                label = "Password Baru",
                onValueChange = { newPassword = it },
                keyboardType = KeyboardType.Password,
                isPasswordField = true,
                isError = showNewPasswordError,
                supportingText = if (showNewPasswordError) {
                    {
                        Text(
                            text = PasswordRules.TOO_SHORT,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            )
                        )
                    }
                } else null
            )
            TextFieldCustom(
                modifier = Modifier.fillMaxWidth(),
                values = confirmPassword,
                label = "Konfirmasi Password Baru",
                onValueChange = { confirmPassword = it },
                keyboardType = KeyboardType.Password,
                isPasswordField = true,
                isError = showConfirmError,
                supportingText = if (showConfirmError) {
                    {
                        Text(
                            text = PasswordRules.CONFIRM_MISMATCH,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            )
                        )
                    }
                } else null
            )
            Spacer(Modifier.height(24.dp))
            ButtonCustom(
                modifier = Modifier.fillMaxWidth(),
                label = if (isLoading) "Menyimpan..." else "Simpan Password",
                enabled = !isLoading,
                onClick = {
                    authViewModel.changePassword(
                        currentPassword = currentPassword,
                        newPassword = newPassword,
                        confirmPassword = confirmPassword
                    )
                }
            )
        }
    }
}
