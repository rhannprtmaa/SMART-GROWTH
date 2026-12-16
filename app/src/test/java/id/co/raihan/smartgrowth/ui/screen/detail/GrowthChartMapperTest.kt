package id.co.raihan.smartgrowth.ui.screen.detail

import id.co.raihan.smartgrowth.data.model.AgeResult
import id.co.raihan.smartgrowth.data.model.ChartPoint
import id.co.raihan.smartgrowth.data.model.ChartType
import id.co.raihan.smartgrowth.data.model.ChildMeasure
import id.co.raihan.smartgrowth.data.model.ChildWithMeasured
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GrowthChartMapperTest {

    @Test
    fun `riwayat TB U diurutkan berdasarkan usia pengukuran`() {
        val child = child(
            measurements = listOf(
                measure(id = 1, ageMonths = 24.0, height = 81.0),
                measure(id = 2, ageMonths = 12.0, height = 71.0),
                measure(id = 3, ageMonths = 18.0, height = 76.5)
            )
        )

        val points = chartPointsFor(child, ChartType.TB_USIA)

        assertEquals(listOf(12.0, 18.0, 24.0), points.map { it.x })
        assertEquals(listOf(71.0, 76.5, 81.0), points.map { it.y })
    }

    @Test
    fun `riwayat memakai measurement terbaru jika daftar kosong`() {
        val child = child(
            measurement = measure(id = 1, ageMonths = null, height = 80.0),
            measurements = emptyList()
        )

        val points = chartPointsFor(child, ChartType.TB_USIA)

        assertEquals(listOf(ChartPoint(x = 24.0, y = 80.0)), points)
    }

    @Test
    fun `nilai tidak valid dan usia di luar rentang disaring`() {
        val child = child(
            measurements = listOf(
                measure(id = 1, ageMonths = 12.0, height = 75.0),
                measure(id = 2, ageMonths = 18.0, height = 0.0),
                measure(id = 3, ageMonths = 24.0, height = -1.0),
                measure(id = 4, ageMonths = 61.0, height = 100.0),
                measure(id = 5, ageMonths = 61.5, height = 110.0)
            )
        )

        val points = chartPointsFor(child, ChartType.TB_USIA)

        assertEquals(listOf(ChartPoint(x = 12.0, y = 75.0)), points)
    }

    @Test
    fun `BB T memakai tinggi sebagai sumbu x dan berat sebagai sumbu y`() {
        val child = child(
            measurement = measure(id = 2, ageMonths = 24.0, height = 81.0, weight = 10.5),
            measurements = listOf(
                measure(id = 1, ageMonths = 12.0, height = 71.0, weight = 8.2),
                measure(id = 2, ageMonths = 24.0, height = 81.0, weight = 10.5)
            )
        )

        val points = chartPointsFor(child, ChartType.BB_TB)

        assertEquals(listOf(ChartPoint(x = 71.0, y = 8.2), ChartPoint(x = 81.0, y = 10.5)), points)
        assertEquals(
            ChartPoint(x = 81.0, y = 10.5),
            latestChartPointFor(child, ChartType.BB_TB)
        )
    }

    @Test
    fun `titik dengan usia sama mempertahankan pengukuran terakhir`() {
        val child = child(
            measurements = listOf(
                measure(id = 1, ageMonths = 12.0, height = 70.0),
                measure(id = 2, ageMonths = 12.0, height = 72.0)
            )
        )

        val points = chartPointsFor(child, ChartType.TB_USIA)

        assertEquals(listOf(ChartPoint(x = 12.0, y = 72.0)), points)
    }

    @Test
    fun `titik terbaru null jika measurement tidak punya tinggi badan`() {
        val child = child(
            measurement = measure(id = 1, ageMonths = null, height = 0.0)
        )

        assertNull(latestChartPointFor(child, ChartType.TB_USIA))
    }

    private fun child(
        measurement: ChildMeasure? = null,
        measurements: List<ChildMeasure> = emptyList()
    ) = ChildWithMeasured(
        id = 1,
        name = "Rafiq",
        gender = "L",
        ageResult = AgeResult(
            years = 2,
            months = 0,
            days = 0,
            totalMonths = 24,
            monthAndDays = "24 bulan 0 hari"
        ),
        measurement = measurement,
        measurements = measurements
    )

    private fun measure(
        id: Int,
        ageMonths: Double?,
        height: Double = 75.0,
        weight: Double = 9.0,
        head: Double = 46.0
    ) = ChildMeasure(
        id = id,
        measuredAt = "2024-01-01",
        heightCm = height,
        weightKg = weight,
        armCm = 13.0,
        headCm = head,
        ageMonths = ageMonths
    )
}
