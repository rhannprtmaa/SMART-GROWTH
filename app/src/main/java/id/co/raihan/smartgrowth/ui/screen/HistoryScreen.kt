package id.co.raihan.smartgrowth.ui.screen

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import id.co.raihan.smartgrowth.data.model.ListMeasure
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.HistoryCard
import id.co.raihan.smartgrowth.ui.components.SelectChildren
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.viewmodel.AuthViewModel
import id.co.raihan.smartgrowth.ui.viewmodel.ChildViewModel

@Composable
fun HistoryScreen(
    navController: NavController,
    authViewModel: AuthViewModel,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current

    val childViewModel: ChildViewModel = viewModel()
    val measureWithChildState by childViewModel.allListMeasureState.collectAsState()

    val childState by childViewModel.allChildState.collectAsState()

    val userRole by authViewModel.userRole.collectAsState()
    val userId by authViewModel.useId.collectAsState()

    var selectedChild by remember { mutableStateOf(-1) }
    var pickerExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(userRole, userId) {
        if (userRole != null) {
            val parentId = if (userRole == "Parent") {
                userId.takeIf { it.isNotBlank() }
            } else {
                null
            }
            childViewModel.getAllChild(parentId)
            childViewModel.getAllChildMeasure(parentId)
        }
    }

    val childrenForSelect = when (childState) {
        is UiState.Success -> (childState as UiState.Success).data
        else -> emptyList()
    }

    val selectedChildName = childrenForSelect
        .firstOrNull { it.id == selectedChild }
        ?.name
        ?: "Pilih Anak"

    val isPickerOpen = selectedChild == -1 || pickerExpanded

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        AppTopBar(
            title = "Riwayat Pertumbuhan",
            showBack = false
        )
        SelectChildren(
            selectedChild = selectedChildName,
            onChildSelected = {
                selectedChild = it
                pickerExpanded = false
            },
            children = childrenForSelect,
            isUser = userRole == "Parent",
            isAdmin = userRole == "Admin",
            selectedChildId = selectedChild,
            expanded = isPickerOpen,
            onExpandedChange = { pickerExpanded = it },
            modifier = if (isPickerOpen) Modifier.weight(1f) else Modifier
        )
        if (selectedChild != -1 && !isPickerOpen) {
            Spacer(Modifier.height(12.dp))
            when (measureWithChildState) {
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
                    val children = (measureWithChildState as UiState.Success<List<ListMeasure>>).data
                    Log.d("HistoryScreen", "Children: ${children.size} data")

                    val filteredChildren = children.filter {
                        it.childrenId == selectedChild
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredChildren) { measure ->
                            HistoryCard(
                                measure = ListMeasure(
                                    measureId = measure.measureId,
                                    name = measure.name,
                                    gender = measure.gender,
                                    measuredAt = measure.measuredAt,
                                    headCm = measure.headCm,
                                    weightKg = measure.weightKg,
                                    armCm = measure.armCm,
                                    heightCm = measure.heightCm,
                                    ageResult = measure.ageResult,
                                    childrenId = measure.childrenId,
                                ),
                                onClick = {
//                                    navController.navigate("detail/${measure.measurements?.id}")
                                }
                            )
                        }
                    }
                }

                is UiState.Empty -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tidak ada data",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                is UiState.Error -> {
                    Toast.makeText(
                        context,
                        (measureWithChildState as UiState.Error).message,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewHistoryScreen() {
    Innovillage6thTheme {
        HistoryScreen(
            navController = rememberNavController(),
            contentPadding = PaddingValues(),
            authViewModel = viewModel()
        )
    }
}