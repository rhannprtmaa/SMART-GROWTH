package id.co.raihan.smartgrowth.ui.screen.detail

import id.co.raihan.smartgrowth.data.model.ChartPoint
import id.co.raihan.smartgrowth.data.model.ChartType
import id.co.raihan.smartgrowth.data.model.ChildMeasure
import id.co.raihan.smartgrowth.data.model.ChildWithMeasured

private const val AGE_UPPER_BOUND = 61.0

/**
 * Mengubah riwayat pengukuran anak menjadi titik-titik grafik sesuai indikator.
 * Tidak mengubah nilai Z-Score; hanya memposisikan data pada sumbu grafik.
 */
fun chartPointsFor(
    child: ChildWithMeasured,
    chartType: ChartType
): List<ChartPoint> {
    val source = child.measurements.ifEmpty { listOfNotNull(child.measurement) }
    return source
        .mapNotNull { measure ->
            val age = measure.ageMonths ?: child.ageResult.totalMonths.toDouble()
            measure.toChartPoint(chartType, age)
        }
        .sortedBy { it.x }
        .associateBy { it.x }
        .values
        .sortedBy { it.x }
}

/**
 * Titik pengukuran terbaru untuk ditandai lebih besar di grafik. Dipisahkan
 * dari urutan sumbu-x karena BB/TB memakai tinggi badan sebagai sumbu-x.
 */
fun latestChartPointFor(
    child: ChildWithMeasured,
    chartType: ChartType
): ChartPoint? {
    val latest = child.measurement ?: child.measurements.lastOrNull() ?: return null
    val age = latest.ageMonths ?: child.ageResult.totalMonths.toDouble()
    return latest.toChartPoint(chartType, age)
}

private fun ChildMeasure.toChartPoint(
    chartType: ChartType,
    ageMonths: Double
): ChartPoint? = when (chartType) {
    ChartType.BB_USIA -> if (
        ageMonths >= 0.0 && ageMonths < AGE_UPPER_BOUND &&
        weightKg.isFinite() && weightKg > 0.0
    ) {
        ChartPoint(x = ageMonths, y = weightKg)
    } else {
        null
    }

    ChartType.TB_USIA -> if (
        ageMonths >= 0.0 && ageMonths < AGE_UPPER_BOUND &&
        heightCm.isFinite() && heightCm > 0.0
    ) {
        ChartPoint(x = ageMonths, y = heightCm)
    } else {
        null
    }

    ChartType.LK_USIA -> if (
        ageMonths >= 0.0 && ageMonths < AGE_UPPER_BOUND &&
        headCm.isFinite() && headCm > 0.0
    ) {
        ChartPoint(x = ageMonths, y = headCm)
    } else {
        null
    }

    ChartType.BB_TB -> if (
        heightCm.isFinite() && heightCm > 0.0 &&
        weightKg.isFinite() && weightKg > 0.0
    ) {
        ChartPoint(x = heightCm, y = weightKg)
    } else {
        null
    }
}
