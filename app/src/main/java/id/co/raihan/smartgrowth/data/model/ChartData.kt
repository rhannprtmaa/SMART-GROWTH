package id.co.raihan.smartgrowth.data.model

data class ChartData(
    val title: String,
    val xLabel: String,
    val yLabel: String,
    val xValues: List<Double>,
    val lines: List<List<Double>>
)

/** Titik data anak pada grafik pertumbuhan. */
data class ChartPoint(
    val x: Double,
    val y: Double
)
