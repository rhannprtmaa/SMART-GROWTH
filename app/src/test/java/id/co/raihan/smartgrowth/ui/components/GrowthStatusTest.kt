package id.co.raihan.smartgrowth.ui.components

import androidx.compose.ui.graphics.Color
import id.co.raihan.smartgrowth.data.health.HazCategory
import id.co.raihan.smartgrowth.data.health.HazClassification
import id.co.raihan.smartgrowth.data.model.ChartData
import id.co.raihan.smartgrowth.data.model.ChartType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GrowthStatusTest {

    private val chartData = ChartData(
        title = "BB/TB",
        xLabel = "Tinggi Badan (cm)",
        yLabel = "Berat Badan (kg)",
        xValues = listOf(70.0, 80.0, 90.0),
        lines = listOf(
            listOf(6.0, 7.0, 8.0), // -3 SD
            listOf(7.0, 8.0, 9.0), // -2 SD
            listOf(8.0, 9.0, 10.0), // -1 SD
            listOf(9.0, 10.0, 11.0), // Median
            listOf(10.0, 11.0, 12.0), // +1 SD
            listOf(11.0, 12.0, 13.0), // +2 SD
            listOf(12.0, 13.0, 14.0) // +3 SD
        )
    )

    @Test
    fun `BB T tidak memberi label status gizi`() {
        val status = getGrowthStatus(
            chartData = chartData,
            chartType = ChartType.BB_TB,
            childX = 80.0,
            // Nilai ini dulu akan terbaca "Sangat Kurus" karena berada
            // di bawah garis -3 SD. Sekarang kartu status harus netral.
            childY = 6.5
        )

        assertEquals("BB/TB: status numerik belum tersedia", status.title)
        assertEquals(
            "Perhitungan WHZ (BB/TB) numerik belum tersedia. " +
                "Grafik kurva WHO tetap ditampilkan sebagai referensi. " +
                "Gunakan indikator TB/U untuk status stunting.",
            status.description
        )
        assertEquals(Color.Gray, status.color)
        assertNull(status.indicator)
    }

    @Test
    fun `HAZ pendek dan sangat pendek menampilkan indikator stunting`() {
        val stunted = growthStatusFromHaz(
            HazClassification(
                zScore = -2.34,
                category = HazCategory.STUNTED
            )
        )
        val severelyStunted = growthStatusFromHaz(
            HazClassification(
                zScore = -4.1,
                category = HazCategory.SEVERELY_STUNTED
            )
        )

        assertEquals("Terindikasi stunting", stunted.indicator)
        assertEquals("Terindikasi stunting berat", severelyStunted.indicator)
    }

    @Test
    fun `HAZ normal dan tinggi menampilkan tidak terindikasi stunting`() {
        val normal = growthStatusFromHaz(
            HazClassification(
                zScore = -0.5,
                category = HazCategory.NORMAL
            )
        )
        val tall = growthStatusFromHaz(
            HazClassification(
                zScore = 3.4,
                category = HazCategory.TALL
            )
        )

        assertEquals("Tidak terindikasi stunting", normal.indicator)
        assertEquals("Tidak terindikasi stunting (tinggi)", tall.indicator)
    }

    @Test
    fun `BB U dan LK U tetap belum didukung`() {
        listOf(ChartType.BB_USIA, ChartType.LK_USIA).forEach { chartType ->
            val status = getGrowthStatus(
                chartData = chartData,
                chartType = chartType,
                childX = 24.0,
                childY = 9.0
            )

            assertEquals("Belum didukung", status.title)
            assertEquals(Color.Gray, status.color)
        }
    }
}
