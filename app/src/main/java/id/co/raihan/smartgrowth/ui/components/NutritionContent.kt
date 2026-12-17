package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.co.raihan.smartgrowth.data.model.Nutritions
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.Spacing
import java.util.Locale

@Composable
fun NutritionContent(
    nutritions: Nutritions
) {
    val rows = listOf(
        "Energi" to nutritions.energi.toNutritionValue("kkal"),
        "Karbohidrat" to nutritions.karbo.toNutritionValue("g"),
        "Lemak" to nutritions.lemak.toNutritionValue("g"),
        "Protein" to nutritions.protein.toNutritionValue("g"),
        "Zat besi" to nutritions.zatBesi.toNutritionValue("mg"),
        "Zinc" to nutritions.zinc.toNutritionValue("mg")
    )

    SectionCard(title = "Kandungan Gizi per Porsi") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.Medium))
        ) {
            rows.forEachIndexed { index, (name, value) ->
                NutritionItem(
                    name = name,
                    value = value,
                    isGray = index % 2 == 0
                )
            }
        }
    }
}

@Composable
fun NutritionItem(
    name: String,
    value: String,
    isGray: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isGray) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                } else {
                    Color.Transparent
                }
            )
            .padding(horizontal = Spacing.M, vertical = Spacing.M - 2.dp)
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun Double?.toNutritionValue(unit: String): String {
    if (this == null || this == 0.0) return "-"
    val format = if (this % 1.0 == 0.0) "%.0f" else "%.1f"
    val number = String.format(Locale.forLanguageTag("id-ID"), format, this)
    return "$number $unit"
}

@Preview(showBackground = true, backgroundColor = 0xFFFAF7F8)
@Composable
fun PreviewNutritionContent() {
    Innovillage6thTheme {
        Column(modifier = Modifier.padding(Spacing.XL)) {
            NutritionContent(
                nutritions = Nutritions(
                    energi = 100.0,
                    karbo = 20.5,
                    lemak = 30.0,
                    protein = 40.0,
                    zatBesi = 0.0,
                    zinc = null
                )
            )
        }
    }
}
