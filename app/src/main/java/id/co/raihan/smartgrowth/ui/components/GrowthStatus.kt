package id.co.raihan.smartgrowth.ui.components

import androidx.compose.ui.graphics.Color
import id.co.raihan.smartgrowth.data.health.HazCategory
import id.co.raihan.smartgrowth.data.health.HazClassification
import id.co.raihan.smartgrowth.data.model.ChartData
import id.co.raihan.smartgrowth.data.model.ChartType
import java.util.Locale

data class GrowthStatus(
    val title: String,
    val description: String,
    val color: Color,
    /**
     * Indikator bahasa awam untuk orang tua, misalnya "Terindikasi stunting".
     * Null untuk indikator yang belum punya status numerik (mis. BB/TB).
     */
    val indicator: String? = null
)

/**
 * Mengubah hasil HAZ menjadi kartu status yang ditampilkan di layar statistik.
 * Judul kartu memuat nilai HAZ dan kategori agar sumber WHO Z-Score terlihat
 * langsung oleh pengguna (dan penguji).
 */
fun growthStatusFromHaz(classification: HazClassification): GrowthStatus {
    val zScore = String.format(
        Locale.forLanguageTag("id-ID"),
        "%.2f",
        classification.zScore
    )
    val category = classification.category

    val color = when (category) {
        HazCategory.SEVERELY_STUNTED -> Color.Red
        HazCategory.STUNTED -> Color(0xFFFF9800)
        HazCategory.NORMAL -> Color(0xFF2E7D32)
        HazCategory.TALL -> Color(0xFF1976D2)
    }

    val indicator = when (category) {
        HazCategory.SEVERELY_STUNTED -> "Terindikasi stunting berat"
        HazCategory.STUNTED -> "Terindikasi stunting"
        HazCategory.NORMAL -> "Tidak terindikasi stunting"
        HazCategory.TALL -> "Tidak terindikasi stunting (tinggi)"
    }

    return GrowthStatus(
        title = "HAZ $zScore (${category.label})",
        description = "Status stunting (WHO Z-Score TB/U): ${category.label}. ${category.explanation}",
        color = color,
        indicator = indicator
    )
}

fun getGrowthStatus(
    chartData: ChartData,
    chartType: ChartType,
    childX: Double,
    childY: Double
): GrowthStatus {

    val xIndex = chartData.xValues
        .mapIndexed { index, value ->
            index to kotlin.math.abs(value - childX)
        }
        .minByOrNull { it.second }
        ?.first ?: return GrowthStatus(
        "Data tidak valid",
        "Nilai tidak ditemukan dalam kurva referensi.",
        Color.Gray
    )

    val lines = chartData.lines.map { it[xIndex] }

    if (lines.size < 7) {
        return GrowthStatus(
            "Kurva tidak valid",
            "Data standar pertumbuhan tidak lengkap.",
            Color.Gray
        )
    }

    return when (chartType) {
        // WHZ (BB/TB) belum dihitung numerik; lihat docs/WHO-ZSCORE.md.
        // Kartu status sengaja netral agar tidak mengklaim diagnosis status
        // gizi yang tidak dihitung dengan metode WHO Z-Score.
        ChartType.BB_TB -> GrowthStatus(
            "BB/TB: status numerik belum tersedia",
            "Perhitungan WHZ (BB/TB) numerik belum tersedia. Grafik kurva WHO tetap ditampilkan sebagai referensi. Gunakan indikator TB/U untuk status stunting.",
            Color.Gray
        )
        ChartType.TB_USIA -> {

            when {
                childY <= lines[0] -> GrowthStatus(
                    "Sangat Pendek",
                    "Tinggi badan sangat rendah dibanding usia.",
                    Color.Red
                )

                childY <= lines[1] -> GrowthStatus(
                    "Pendek",
                    "Tinggi badan di bawah standar usia.",
                    Color(0xFFFF9800)
                )

                childY <= lines[6] -> GrowthStatus(
                    "Normal",
                    "Tinggi badan sesuai usia.",
                    Color(0xFF2E7D32)
                )

                else -> GrowthStatus(
                    "Tinggi",
                    "Tinggi badan di atas rata-rata usia.",
                    Color(0xFF1976D2)
                )
            }
        }

        else -> GrowthStatus(
            "Belum didukung",
            "Chart ini belum memiliki status klasifikasi.",
            Color.Gray
        )
    }
}

