package id.co.raihan.smartgrowth.ui.screen.detail

import android.util.Log
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import id.co.raihan.smartgrowth.R
import id.co.raihan.smartgrowth.data.health.HazAssessment
import id.co.raihan.smartgrowth.data.health.assessHaz
import id.co.raihan.smartgrowth.data.model.AgeResult
import id.co.raihan.smartgrowth.data.model.AllRecipes
import id.co.raihan.smartgrowth.data.model.ChartType
import id.co.raihan.smartgrowth.data.model.ChildMeasure
import id.co.raihan.smartgrowth.data.model.ChildWithMeasured
import id.co.raihan.smartgrowth.data.model.Gender
import id.co.raihan.smartgrowth.data.model.insertRekomendasiAi
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AiRecommendationText
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.BasicLineChart
import id.co.raihan.smartgrowth.ui.components.DetailItemCard
import id.co.raihan.smartgrowth.ui.components.GrowthChartLegend
import id.co.raihan.smartgrowth.ui.components.GrowthStatus
import id.co.raihan.smartgrowth.ui.components.GrowthStatusCard
import id.co.raihan.smartgrowth.ui.components.MpasiItemCard
import id.co.raihan.smartgrowth.ui.components.getGrowthStatus
import id.co.raihan.smartgrowth.ui.components.growthStatusFromHaz
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.PageBackground
import id.co.raihan.smartgrowth.ui.theme.Primary
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.SurfaceVariant
import id.co.raihan.smartgrowth.ui.theme.TextPrimary
import id.co.raihan.smartgrowth.ui.theme.TextSecondary
import id.co.raihan.smartgrowth.ui.viewmodel.ChildViewModel
import id.co.raihan.smartgrowth.ui.viewmodel.HealthViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun StatisticContent(
    navController: NavController,
    child: ChildWithMeasured
) {

    val context = LocalContext.current

    val viewmodel: HealthViewModel = viewModel()
    val childViewModel: ChildViewModel = viewModel()


    val recipeState by viewmodel.recipesAgeState.collectAsState()

    val rekomendasiAiState by childViewModel.rekomendasiAiState.collectAsState()


    var selectedChartType by remember { mutableStateOf(ChartType.TB_USIA) }

    var showDialog by remember { mutableStateOf(false) }

    val gender = when (child.gender) {
        "L" -> {
            Gender.Male
        }

        "P" -> {
            Gender.Female
        }

        else -> Gender.Male
    }

    LaunchedEffect(child) {
        viewmodel.getALlRecipesByAge(child.ageResult.totalMonths)
    }




    Log.d("Statistic", "StatisticContent: $gender")

    val chartData = provideChartData(
        gender = gender,
        chartType = selectedChartType,
    )

    if (showDialog) {
        Dialog(
            onDismissRequest = {
                showDialog = false
            }
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp)
                    .padding(16.dp)
            ) {
                when (val state = rekomendasiAiState) {
                    is UiState.Success -> {
                        val data = state.data

                        LazyColumn(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {

                            item {
                                Text(
                                    text = "Hasil Analisis Gizi",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 16.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            item {
                                Divider()
                            }

                            // 🔹 Diagnosis Section
                            item {
                                Text(
                                    text = "Diagnosis",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            item {
                                Text(
                                    text = "TB/U : ${data.ttAge}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 10.sp
                                    ),
                                )
                                Text(
                                    text = "BB/U : ${data.bbAge}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 10.sp
                                    )
                                )
                                Text(
                                    text = "BB/TB : ${data.bbTt}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 10.sp
                                    )
                                )
                            }
                            item {
                                Divider()
                            }
                            item {
                                Text(
                                    text = "Rekomendasi",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            item {
                                AiRecommendationText(data.desc)
                            }

                            item {
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                    }

                    is UiState.Error -> {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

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

                    is UiState.Empty -> {
                        Box(
                            modifier = Modifier.padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Belum ada data")
                        }
                    }
                }
            }

        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {


            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DetailItemCard(
                    painter = painterResource(R.drawable.babyface),
                    title = "Usia anak",
                    value = child.ageResult.monthAndDays,
                    sizeFont = 18,
                    modifier = Modifier.size(height = 130.dp, width = 225.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    DetailItemCard(
                        painter = painterResource(R.drawable.trust),
                        title = "Berat (kg)",
                        value = child.measurement?.weightKg.toString(),
                    )
                    DetailItemCard(
                        painter = painterResource(R.drawable.length),
                        title = "Tinggi (cm)",
                        value = child.measurement?.heightCm.toString(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    DetailItemCard(
                        painter = painterResource(R.drawable.raisinghand),
                        title = "LiLA (cm)",
                        value = child.measurement?.armCm.toString(),
                    )
                    DetailItemCard(
                        painter = painterResource(R.drawable.headbrain),
                        title = "LK (cm)",
                        value = child.measurement?.headCm.toString(),
                    )
                }
            }
        }
        item {
            val points = chartPointsFor(child, selectedChartType)
            val latestPoint = latestChartPointFor(child, selectedChartType)
            val showHazZones = selectedChartType == ChartType.TB_USIA

            val berat = child.measurement?.weightKg
            val tinggi = child.measurement?.heightCm
            val lingkarKepala = child.measurement?.headCm
            val usia = child.ageResult.totalMonths.toDouble()

            val childPoint: Pair<Double?, Double?> = when (selectedChartType) {

                ChartType.BB_USIA -> usia to berat

                ChartType.TB_USIA -> usia to tinggi

                ChartType.BB_TB -> tinggi to berat

                ChartType.LK_USIA -> usia to lingkarKepala
            }
            val childX = childPoint.first
            val childY = childPoint.second

            // HAZ dihitung lokal dari tabel LMS WHO 2006 (lihat data/health/WhoZScore.kt).
            val growthStatus = when {
                selectedChartType == ChartType.TB_USIA -> {
                    when (
                        val assessment = assessHaz(
                            gender = child.gender,
                            ageMonths = child.ageResult.totalMonths,
                            heightCm = tinggi
                        )
                    ) {
                        is HazAssessment.Available ->
                            growthStatusFromHaz(assessment.classification)

                        is HazAssessment.Unavailable -> GrowthStatus(
                            title = assessment.title,
                            description = assessment.description,
                            color = Color.Gray
                        )
                    }
                }

                childY == null || childY <= 0.0 ||
                    (selectedChartType == ChartType.BB_TB &&
                        (childX == null || childX <= 0.0)) -> GrowthStatus(
                    title = "Data belum lengkap",
                    description = "Nilai pengukuran belum tersedia, sehingga status pertumbuhan belum bisa dihitung.",
                    color = Color.Gray
                )

                else -> getGrowthStatus(
                    chartData = chartData,
                    chartType = selectedChartType,
                    childX = childX ?: 0.0,
                    childY = childY
                )
            }

            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(Radius.Card),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Grafik Pertumbuhan",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Box(
                            modifier = Modifier
                                .background(
                                    color = SurfaceVariant,
                                    shape = RoundedCornerShape(Radius.Small)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = chartSummaryText(child, selectedChartType),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChartType.entries.forEach { type ->
                            val selected = type == selectedChartType
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(Radius.Medium))
                                    .background(if (selected) Primary else SurfaceVariant)
                                    .clickable { selectedChartType = type },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = chartTypeLabel(type),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) Color.White else TextSecondary
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = chartData.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Sumbu Y: ${chartData.yLabel}",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }

                    BasicLineChart(
                        modifier = Modifier.fillMaxWidth(),
                        chartData = chartData,
                        points = points,
                        latestPoint = latestPoint,
                        showHazZones = showHazZones
                    )

                    GrowthChartLegend(showHazZones = showHazZones)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            GrowthStatusCard(
                status = growthStatus,
                modifier = Modifier.padding(horizontal = 20.dp),
                onClick = {
                    showDialog = true
                    childViewModel.getRekomendasiAi(
                        insert = insertRekomendasiAi(
                            sex = if (child.gender == "L") 1 else 0,
                            age = child.ageResult.totalMonths,
                            height = child.measurement?.heightCm ?: 0.0,
                            weight = child.measurement?.weightKg ?: 0.0
                        )
                    )
                }
            )
        }

        if (recipeState is UiState.Success) {
            val recipes = (recipeState as UiState.Success<List<AllRecipes>>).data
            if (recipes.isNotEmpty()) {
                item {
                    AppTopBar(
                        title = "Rekomendasi Makanan",
                        showBack = false,
                        modifier = Modifier.background(Color.White)
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Lihat Semua",
                            style = MaterialTheme.typography.titleSmall.copy(
                                textDecoration = TextDecoration.Underline
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                navController.navigate("health")
                            }
                        )
                    }
                }
                items(recipes) { mpasi ->
                    MpasiItemCard(
                        navController = navController,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        fontTitle = MaterialTheme.typography.titleMedium.copy(
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        fontBody = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp
                        ),
                        item = mpasi
                    )
                }
            } else {
                item {
                    AppTopBar(
                        title = "Rekomendasi",
                        showBack = false,
                        modifier = Modifier.background(Color.White)
                    )
                }
                item {
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .padding(horizontal = 32.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.secondary,
                                        shape = RoundedCornerShape(12.dp)
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Bayi usia 0–5 bulan cukup ASI eksklusif",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.sp
                                    ),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

            }
        }

    }
}

private fun chartTypeLabel(type: ChartType): String = when (type) {
    ChartType.BB_TB -> "BB/TB"
    ChartType.BB_USIA -> "BB/U"
    ChartType.TB_USIA -> "TB/U"
    ChartType.LK_USIA -> "LK/U"
}

private fun chartSummaryText(
    child: ChildWithMeasured,
    chartType: ChartType
): String {
    val latest = latestChartPointFor(child, chartType) ?: return "Belum ada data"
    return when (chartType) {
        ChartType.BB_TB ->
            "${formatMeasurementNumber(latest.x)} cm · ${formatMeasurementNumber(latest.y)} kg"

        ChartType.BB_USIA ->
            "${formatAgeMonths(latest.x)} bln · ${formatMeasurementNumber(latest.y)} kg"

        ChartType.TB_USIA ->
            "${formatAgeMonths(latest.x)} bln · ${formatMeasurementNumber(latest.y)} cm"

        ChartType.LK_USIA ->
            "${formatAgeMonths(latest.x)} bln · ${formatMeasurementNumber(latest.y)} cm"
    }
}

private fun formatAgeMonths(months: Double): String {
    if (!months.isFinite()) return "0"
    return months.roundToInt().toString()
}

private fun formatMeasurementNumber(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = value.roundToInt()
    return if (abs(value - rounded) < 0.05) {
        rounded.toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

@Preview(showBackground = true, widthDp = 480, heightDp = 1400)
@Composable
fun PreviewStaticContent() {
    Innovillage6thTheme {
        StatisticContent(
            navController = rememberNavController(),
            child = ChildWithMeasured(
                id = 1,
                name = "Rafiq",
                ageResult = AgeResult(
                    years = 2,
                    months = 0,
                    days = 0,
                    totalMonths = 24,
                    monthAndDays = "24 bulan 0 hari"
                ),
                gender = "L",
                measurement = ChildMeasure(
                    id = 3,
                    measuredAt = "2023-01-01",
                    heightCm = 81.0,
                    weightKg = 10.5,
                    armCm = 14.0,
                    headCm = 48.0,
                    ageMonths = 24.0
                ),
                measurements = listOf(
                    ChildMeasure(
                        id = 1,
                        measuredAt = "2022-01-01",
                        heightCm = 71.0,
                        weightKg = 8.2,
                        armCm = 13.0,
                        headCm = 45.0,
                        ageMonths = 12.0
                    ),
                    ChildMeasure(
                        id = 2,
                        measuredAt = "2022-07-01",
                        heightCm = 76.5,
                        weightKg = 9.4,
                        armCm = 13.5,
                        headCm = 46.8,
                        ageMonths = 18.0
                    ),
                    ChildMeasure(
                        id = 3,
                        measuredAt = "2023-01-01",
                        heightCm = 81.0,
                        weightKg = 10.5,
                        armCm = 14.0,
                        headCm = 48.0,
                        ageMonths = 24.0
                    )
                )
            )
        )
    }
}

//    val yearList = remember {
//        getAvailableYears()
//    }
//    var selectedYear by remember { mutableStateOf(yearList.first()) }
//    val monthList = remember(selectedYear) {
//        getAvailableMonthsByYear(selectedYear)
//    }
//    var selectedMonth by remember { mutableStateOf(monthList.first()) }

//item {
//            Row(
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .padding(horizontal = 20.dp),
//                horizontalArrangement = Arrangement.spacedBy(8.dp)
//            ) {
//                FilterDropdown(
//                    selectedValue = selectedMonth,
//                    items = monthList,
//                    onItemSelected = {
//                        selectedMonth = it
//                    },
//                    modifier = Modifier.weight(1f)
//                )
//                FilterDropdown(
//                    selectedValue = selectedYear,
//                    items = yearList,
//                    onItemSelected = {
//                        selectedYear = it
//                    },
//                    modifier = Modifier.width(150.dp)
//                )
//            }
//        }