package id.co.raihan.smartgrowth.ui.screen.family

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import id.co.raihan.smartgrowth.data.model.InsertUpdateUser
import id.co.raihan.smartgrowth.data.model.User
import id.co.raihan.smartgrowth.data.utils.NikRules
import id.co.raihan.smartgrowth.data.utils.defaultParentAvatar
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.CardListCard
import id.co.raihan.smartgrowth.ui.components.ParentAvatarImage
import id.co.raihan.smartgrowth.ui.components.TextFieldCustom
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.viewmodel.AuthViewModel
import id.co.raihan.smartgrowth.ui.viewmodel.UserViewModel

@Composable
fun ProfileParentScreen(
    navController: NavController,
    idUser: String,
    authViewModel: AuthViewModel,
    contentPadding: PaddingValues
) {

    val context = LocalContext.current

    val userViewModel: UserViewModel = viewModel()
    val state by userViewModel.userId.collectAsState()
    val updateState by userViewModel.updateState.collectAsState()
    val userRole by authViewModel.userRole.collectAsState()

    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var fatherName by remember { mutableStateOf("") }
    var nik by remember { mutableStateOf("") }
    var kk by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }


    var isEditMode by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }

    val showNikError = enabled && nik.isNotEmpty() && !NikRules.isValid(nik)

    LaunchedEffect(idUser) {
        userViewModel.getUserById(idUser)
    }

    LaunchedEffect(state) {
        if (state is UiState.Success) {
            val users = (state as UiState.Success<User>).data

            name = users.name
            fatherName = users.fatherName.orEmpty()
            nik = users.nik.orEmpty()
            kk = users.kk.orEmpty()
            phone = users.phone.orEmpty()
            address = users.address
            email = users.email
        }
    }

    LaunchedEffect(state) {
        if (state is UiState.Error) {
            Toast.makeText(
                context,
                (state as UiState.Error).message,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LaunchedEffect(updateState) {
        when (updateState) {
            is UiState.Success -> {
                Toast.makeText(
                    context,
                    (updateState as UiState.Success).data,
                    Toast.LENGTH_SHORT
                ).show()

                enabled = false
                isEditMode = false
                userViewModel.clearUpdateState()
            }

            is UiState.Error -> {
                Toast.makeText(
                    context,
                    (updateState as UiState.Error).message,
                    Toast.LENGTH_SHORT
                ).show()

                enabled = false
                isEditMode = false
                userViewModel.clearUpdateState()
            }

            else -> Unit
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = {
                Text(
                    text = "Update",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            text = {
                Text(text = "Yakin ki mau Simpan perubahan?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nik.isNotBlank() && !NikRules.isValid(nik)) {
                            Toast.makeText(
                                context,
                                NikRules.ERROR_MESSAGE,
                                Toast.LENGTH_LONG
                            ).show()
                            showDialog = false
                            return@Button
                        }
                        userViewModel.updateUser(
                            InsertUpdateUser(
                                id = idUser,
                                name = name,
                                fatherName = fatherName,
                                nik = nik,
                                kk = kk,
                                email = email,
                                phone = phone,
                                address = address
                            )
                        )
                        enabled = false
                        isEditMode = false
                        showDialog = false
                    }
                ) {
                    Text(
                        text = "Simpan",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    )
                }
            },
            dismissButton = {
                Button(
                    onClick = {
                        enabled = false
                        isEditMode = false
                        showDialog = false
                    }
                ) {
                    Text(
                        text = "Kembali",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    )
                }
            }
        )
    }

//    if (updateState is UiState.Loading) {
//        Box(
//            modifier = Modifier
//                .fillMaxSize(),
//            contentAlignment = Alignment.Center
//        ) {
//            CircularProgressIndicator(
//                color = MaterialTheme.colorScheme.secondary
//            )
//        }
//    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
        AppTopBar(
            title = "Profile Orang Tua",
            showBack = true,
            onBackClick = {
                navController.popBackStack()
            },
            showEdit = true,
            isEditMode = isEditMode,
            onSaveClick = {
                if (isEditMode) {
                    showDialog = true
                } else {
                    enabled = true
                    isEditMode = true
                }
            }
        )

        when (val user = state) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            is UiState.Success -> {

                val user = user.data
                val children = user.children ?: emptyList()


                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    item {
                        Column(
                            Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ParentAvatarImage(
                                    avatar = defaultParentAvatar(user.id),
                                    size = 64.dp
                                )
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = name.ifBlank { "Orang Tua" },
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.Black
                                    )
                                    Text(
                                        text = "Orang Tua / Wali",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.Gray
                                    )
                                }
                            }
                            Text(
                                text = "Informasi Orang Tua",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.Black
                            )
                            TextFieldCustom(
                                modifier = Modifier.fillMaxWidth(),
                                values = name,
                                label = "Nama Ibu",
                                onValueChange = {
                                    name = it

                                },
                                keyboardType = KeyboardType.Text,
                                enabled = enabled
                            )
                            TextFieldCustom(
                                modifier = Modifier.fillMaxWidth(),
                                values = fatherName,
                                label = "Nama Ayah",
                                onValueChange = {
                                    fatherName = it
                                },
                                keyboardType = KeyboardType.Text,
                                enabled = enabled
                            )
                            TextFieldCustom(
                                modifier = Modifier.fillMaxWidth(),
                                values = nik,
                                label = "NIK",
                                onValueChange = {
                                    nik = it
                                },
                                keyboardType = KeyboardType.Number,
                                enabled = enabled,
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
                            TextFieldCustom(
                                modifier = Modifier.fillMaxWidth(),
                                values = kk,
                                label = "KK",
                                onValueChange = {
                                    kk = it
                                },
                                keyboardType = KeyboardType.Number,
                                enabled = enabled
                            )
                            TextFieldCustom(
                                modifier = Modifier.fillMaxWidth(),
                                values = email,
                                label = "Email",
                                onValueChange = {
                                    email = it
                                },
                                keyboardType = KeyboardType.Email,
                                enabled = enabled
                            )
                            TextFieldCustom(
                                modifier = Modifier.fillMaxWidth(),
                                values = phone,
                                label = "No. Handphone",
                                onValueChange = {
                                    phone = it
                                },
                                keyboardType = KeyboardType.Number,
                                enabled = enabled
                            )
                            TextFieldCustom(
                                modifier = Modifier.fillMaxWidth(),
                                values = address,
                                label = "Alamat",
                                onValueChange = {
                                    address = it
                                },
                                keyboardType = KeyboardType.Text,
                                enabled = enabled
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Anak - Anak",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.Black
                            )
                            if(userRole == "Admin"){
                                Text(
                                    text = "Tambah",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = TextDecoration.Underline
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable(
                                        onClick = {
                                            navController.navigate("add-children")
                                        }
                                    )
                                )
                            }
                        }
                    }


                    if (children.isEmpty()) {
                        item {
                            Text(
                                text = "Belum ada data anak",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Gray,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                            )
                        }
                    } else {
                        items(children) { child ->
                            CardListCard(
                                name = child.nameChild,
                                gender = child.gender,
                                onClick = {
                                    navController.navigate("profile-children/${child.id}")
                                },
                                ageResult = child.ageResult
                            )
                        }
                    }
                }

            }
            else -> Unit
        }
    }
}


@Preview(showBackground = true)
@Composable
fun PreviewProfileFamilyScreen() {
    Innovillage6thTheme {
        ProfileParentScreen(
            navController = rememberNavController(),
            idUser = "",
            contentPadding = PaddingValues(),
            authViewModel = viewModel()
        )
    }
}