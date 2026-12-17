package id.co.raihan.smartgrowth.ui.screen.health

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import id.co.raihan.smartgrowth.R
import id.co.raihan.smartgrowth.data.model.Nutritions
import id.co.raihan.smartgrowth.data.model.Recipes
import id.co.raihan.smartgrowth.ui.common.UiState
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.ButtonCustom
import id.co.raihan.smartgrowth.ui.components.NutritionContent
import id.co.raihan.smartgrowth.ui.components.SimpleDescriptionContent
import id.co.raihan.smartgrowth.ui.theme.Elevation
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.PageBackground
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import id.co.raihan.smartgrowth.ui.viewmodel.HealthViewModel

@Composable
fun DetailMpasiScreen(
    navController: NavController,
    contentPadding: PaddingValues,
    id: Int
) {
    val viewModel: HealthViewModel = viewModel()
    val recipeByIdState by viewModel.recipeByIdState.collectAsState()

    LaunchedEffect(id) {
        viewModel.getRecipeById(id)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .padding(contentPadding)
    ) {
        AppTopBar(
            title = "Detail Resep",
            showBack = true,
            onBackClick = {
                navController.popBackStack()
            }
        )
        when (val state = recipeByIdState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            is UiState.Error -> {
                ErrorState(
                    message = state.message,
                    onRetry = { viewModel.getRecipeById(id) }
                )
            }

            is UiState.Empty -> {
                ErrorState(
                    message = "Resep tidak ditemukan.",
                    onRetry = { viewModel.getRecipeById(id) }
                )
            }

            is UiState.Success -> {
                RecipeDetailContent(item = state.data)
            }
        }
    }
}

@Composable
private fun RecipeDetailContent(item: Recipes) {
    val fallbackPainter = painterResource(R.drawable.bubur)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = Spacing.XL,
            vertical = Spacing.L
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.L)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(Radius.Card),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = Elevation.Card
                )
            ) {
                AsyncImage(
                    model = item.image?.takeIf { it.isNotBlank() } ?: R.drawable.bubur,
                    contentDescription = item.title,
                    placeholder = fallbackPainter,
                    error = fallbackPainter,
                    fallback = fallbackPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(Radius.Card))
                )
            }
        }

        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.M)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(Radius.Field),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = Spacing.M,
                            vertical = Spacing.S - 2.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.babyface),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = item.age,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (item.recipeIngredients.isNotEmpty()) {
            item {
                SimpleDescriptionContent(
                    title = "Bahan",
                    items = item.recipeIngredients
                )
            }
        }

        if (item.recipeSpices.isNotEmpty()) {
            item {
                SimpleDescriptionContent(
                    title = "Bumbu",
                    items = item.recipeSpices
                )
            }
        }

        if (item.recipeSteps.isNotEmpty()) {
            item {
                SimpleDescriptionContent(
                    title = "Cara Membuat",
                    items = item.recipeSteps,
                    numbered = true
                )
            }
        }

        if (item.fruits.isNotEmpty()) {
            item {
                SimpleDescriptionContent(
                    title = "Buah",
                    items = item.fruits
                )
            }
        }

        item {
            NutritionContent(
                nutritions = item.nutritions
            )
        }

        item {
            Spacer(modifier = Modifier.height(Spacing.XS))
        }
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.XXL),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Gagal memuat resep",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(Spacing.S))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.L))
        ButtonCustom(
            label = "Coba Lagi",
            modifier = Modifier.fillMaxWidth(),
            onClick = onRetry
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFAF7F8)
@Composable
fun PreviewDetailMpasiScreen() {
    Innovillage6thTheme {
        RecipeDetailContent(
            item = Recipes(
                id = 1,
                image = "",
                title = "Bubur Kanji Rumbi Ayam dan Udang",
                age = "8-12 bulan",
                recipeIngredients = listOf(
                    "100 gram beras",
                    "50 gram wortel, diparut",
                    "500 ml air"
                ),
                recipeSpices = listOf(
                    "1 siung bawang putih",
                    "Garam secukupnya"
                ),
                recipeSteps = listOf(
                    "Cuci beras hingga bersih.",
                    "Rebus air hingga mendidih.",
                    "Masukkan bahan dan masak hingga lunak."
                ),
                nutritions = Nutritions(
                    energi = 120.0,
                    karbo = 20.0,
                    lemak = 2.5,
                    protein = 4.0,
                    zatBesi = 1.2,
                    zinc = 0.8
                ),
                fruits = listOf(
                    "Pisang lumat sebagai camilan"
                )
            )
        )
    }
}
