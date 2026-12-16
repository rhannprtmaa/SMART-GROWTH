package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.continuous
import com.patrykandpatrick.vico.compose.cartesian.layer.point
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.data.ExtraStore
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import id.co.raihan.smartgrowth.data.model.ChartData
import id.co.raihan.smartgrowth.data.model.ChartPoint
import id.co.raihan.smartgrowth.ui.screen.detail.provideMaleTbUsia2Year
import id.co.raihan.smartgrowth.ui.theme.ChartChildLine
import id.co.raihan.smartgrowth.ui.theme.ChartChildPoint
import id.co.raihan.smartgrowth.ui.theme.ChartReferenceLine
import id.co.raihan.smartgrowth.ui.theme.ChartReferenceMedian
import id.co.raihan.smartgrowth.ui.theme.ChartZoneNormal
import id.co.raihan.smartgrowth.ui.theme.ChartZoneNormalBorder
import id.co.raihan.smartgrowth.ui.theme.ChartZoneSevere
import id.co.raihan.smartgrowth.ui.theme.ChartZoneSevereBorder
import id.co.raihan.smartgrowth.ui.theme.ChartZoneStunted
import id.co.raihan.smartgrowth.ui.theme.ChartZoneStuntedBorder
import id.co.raihan.smartgrowth.ui.theme.ChartZoneTall
import id.co.raihan.smartgrowth.ui.theme.ChartZoneTallBorder
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.PageBackground
import id.co.raihan.smartgrowth.ui.theme.Radius
import id.co.raihan.smartgrowth.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private const val ZONE_FILL_SPLIT_BELOW = -1_000_000.0
private const val ZONE_FILL_SPLIT_ABOVE = 1_000_000.0
private const val CHART_HEIGHT_DP = 310

/**
 * Grafik pertumbuhan Vico 2.4.0.
 * - Selalu menampilkan 7 kurva referensi WHO.
 * - Untuk TB/U ([showHazZones] = true) ditambahkan pita zona Normal, Pendek,
 *   Sangat Pendek, dan Tinggi memakai AreaFill bawaan Vico.
 * - Riwayat pengukuran anak diplot sebagai satu seri garis + titik; titik
 *   terbaru ([latestPoint]) diperbesar dengan halo putih.
 */
@Composable
fun BasicLineChart(
    modifier: Modifier = Modifier,
    chartData: ChartData,
    points: List<ChartPoint> = emptyList(),
    latestPoint: ChartPoint? = null,
    showHazZones: Boolean = false
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val scrollState = rememberVicoScrollState(scrollEnabled = false)

    val xValues = chartData.xValues
    val lines = chartData.lines
    val hasReferenceCurves = xValues.isNotEmpty() && lines.size >= 7 &&
        lines.take(7).all { it.size == xValues.size }
    val zonesEnabled = showHazZones && hasReferenceCurves

    val normalPointComponent = rememberShapeComponent(
        fill = fill(ChartChildPoint),
        shape = CorneredShape.Pill,
        strokeFill = fill(Color.White),
        strokeThickness = 1.5.dp
    )
    val latestPointComponent = rememberShapeComponent(
        fill = fill(ChartChildPoint),
        shape = CorneredShape.Pill,
        strokeFill = fill(Color.White),
        strokeThickness = 2.5.dp
    )
    val normalPoint = LineCartesianLayer.point(normalPointComponent, 8.dp)
    val latestPointStyle = LineCartesianLayer.point(latestPointComponent, 13.dp)

    val childPointProvider = remember(normalPoint, latestPointStyle, latestPoint) {
        object : LineCartesianLayer.PointProvider {
            override fun getPoint(
                entry: LineCartesianLayerModel.Entry,
                seriesIndex: Int,
                extraStore: ExtraStore
            ): LineCartesianLayer.Point {
                val target = latestPoint
                val isLatest = target != null &&
                    abs(entry.x - target.x) < 1e-6 &&
                    abs(entry.y - target.y) < 1e-6
                return if (isLatest) latestPointStyle else normalPoint
            }

            override fun getLargestPoint(extraStore: ExtraStore): LineCartesianLayer.Point =
                latestPointStyle
        }
    }

    val childLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(ChartChildLine)),
        stroke = LineCartesianLayer.LineStroke.continuous(2.5.dp, StrokeCap.Round),
        pointProvider = childPointProvider
    )

    val transparentFill = LineCartesianLayer.LineFill.single(fill(Color.Transparent))
    val zeroStroke = LineCartesianLayer.LineStroke.continuous(0.dp)

    // Empat seri pengisi zona digambar lebih dulu agar seluruh garis kurva
    // tetap berada di atas pita warna.
    val zoneNormalFillLine = LineCartesianLayer.rememberLine(
        fill = transparentFill,
        stroke = zeroStroke,
        areaFill = LineCartesianLayer.AreaFill.single(
            fill = fill(ChartZoneNormal),
            splitY = { ZONE_FILL_SPLIT_BELOW }
        )
    )
    val zoneTallFillLine = LineCartesianLayer.rememberLine(
        fill = transparentFill,
        stroke = zeroStroke,
        areaFill = LineCartesianLayer.AreaFill.single(
            fill = fill(ChartZoneTall),
            splitY = { ZONE_FILL_SPLIT_ABOVE }
        )
    )
    val zoneStuntedFillLine = LineCartesianLayer.rememberLine(
        fill = transparentFill,
        stroke = zeroStroke,
        areaFill = LineCartesianLayer.AreaFill.single(
            fill = fill(ChartZoneStunted),
            splitY = { ZONE_FILL_SPLIT_BELOW }
        )
    )
    val zoneSevereFillLine = LineCartesianLayer.rememberLine(
        fill = transparentFill,
        stroke = zeroStroke,
        areaFill = LineCartesianLayer.AreaFill.single(
            fill = fill(ChartZoneSevere),
            splitY = { ZONE_FILL_SPLIT_BELOW }
        )
    )

    val thinReferenceLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(ChartReferenceLine)),
        stroke = LineCartesianLayer.LineStroke.continuous(1.dp)
    )
    val medianReferenceLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(ChartReferenceMedian)),
        stroke = LineCartesianLayer.LineStroke.continuous(1.3.dp)
    )
    val severeBorderLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(ChartZoneSevereBorder)),
        stroke = LineCartesianLayer.LineStroke.continuous(1.6.dp)
    )
    val stuntedBorderLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(ChartZoneStuntedBorder)),
        stroke = LineCartesianLayer.LineStroke.continuous(1.6.dp)
    )
    val tallBorderLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(ChartZoneTallBorder)),
        stroke = LineCartesianLayer.LineStroke.continuous(1.6.dp)
    )

    // Jumlah seri model dan lineProvider harus selalu sama. Tanpa titik anak,
    // seri terakhir tidak boleh ikut didaftarkan di provider.
    val hasChildSeries = points.isNotEmpty()
    val lineProvider = remember(
        zonesEnabled,
        hasChildSeries,
        zoneNormalFillLine,
        zoneTallFillLine,
        zoneStuntedFillLine,
        zoneSevereFillLine,
        thinReferenceLine,
        medianReferenceLine,
        severeBorderLine,
        stuntedBorderLine,
        tallBorderLine,
        childLine
    ) {
        if (zonesEnabled) {
            if (hasChildSeries) {
                LineCartesianLayer.LineProvider.series(
                    zoneNormalFillLine,
                    zoneTallFillLine,
                    zoneStuntedFillLine,
                    zoneSevereFillLine,
                    severeBorderLine,
                    stuntedBorderLine,
                    thinReferenceLine,
                    medianReferenceLine,
                    thinReferenceLine,
                    thinReferenceLine,
                    tallBorderLine,
                    childLine
                )
            } else {
                LineCartesianLayer.LineProvider.series(
                    zoneNormalFillLine,
                    zoneTallFillLine,
                    zoneStuntedFillLine,
                    zoneSevereFillLine,
                    severeBorderLine,
                    stuntedBorderLine,
                    thinReferenceLine,
                    medianReferenceLine,
                    thinReferenceLine,
                    thinReferenceLine,
                    tallBorderLine
                )
            }
        } else {
            if (hasChildSeries) {
                LineCartesianLayer.LineProvider.series(
                    thinReferenceLine,
                    thinReferenceLine,
                    thinReferenceLine,
                    medianReferenceLine,
                    thinReferenceLine,
                    thinReferenceLine,
                    thinReferenceLine,
                    childLine
                )
            } else {
                LineCartesianLayer.LineProvider.series(
                    thinReferenceLine,
                    thinReferenceLine,
                    thinReferenceLine,
                    medianReferenceLine,
                    thinReferenceLine,
                    thinReferenceLine,
                    thinReferenceLine
                )
            }
        }
    }

    LaunchedEffect(chartData, points, zonesEnabled) {
        modelProducer.runTransaction {
            lineSeries {
                if (zonesEnabled) {
                    // Urutan pengisian: Normal (di bawah +3 SD), Tinggi (di atas
                    // +3 SD), Pendek (di bawah -2 SD), Sangat Pendek (di bawah -3 SD).
                    series(xValues, lines[6])
                    series(xValues, lines[6])
                    series(xValues, lines[1])
                    series(xValues, lines[0])
                }
                if (hasReferenceCurves) {
                    lines.take(7).forEach { line ->
                        series(xValues, line)
                    }
                } else {
                    lines.forEach { line ->
                        if (line.size == xValues.size) {
                            series(xValues, line)
                        }
                    }
                }
                if (hasChildSeries) {
                    series(points.map { it.x }, points.map { it.y })
                }
            }
        }
    }

    val xStep = remember(chartData) {
        xValues.zipWithNext { a, b -> b - a }
            .filter { it > 0.0 }
            .minOrNull()
            ?: 1.0
    }

    val allY = remember(chartData, points) {
        chartData.lines.flatten() + points.map { it.y }
    }
    val dataMinY = allY.minOrNull() ?: 0.0
    val dataMaxY = allY.maxOrNull() ?: 100.0
    val rawSpan = (dataMaxY - dataMinY).let { if (it > 0.0 && it.isFinite()) it else 1.0 }
    val yStep = remember(rawSpan) { niceAxisStep(rawSpan, targetIntervals = 5) }
    val minY = (floor((dataMinY - 0.001) / yStep) * yStep).coerceAtLeast(0.0)
    val maxY = ceil((dataMaxY + 0.001) / yStep) * yStep

    val refMinX = xValues.minOrNull() ?: 0.0
    val refMaxX = xValues.maxOrNull() ?: 60.0
    val minX = minOf(refMinX, points.minOfOrNull { it.x } ?: refMinX)
    val maxX = maxOf(refMaxX, points.maxOfOrNull { it.x } ?: refMaxX)

    val xLabelSpacing = remember(minX, maxX, xStep) {
        val intervalCount = if (xStep > 0.0) (maxX - minX) / xStep else 1.0
        (intervalCount / 5.0).roundToInt().coerceAtLeast(1)
    }

    val rangeProvider = remember(minX, maxX, minY, maxY) {
        CartesianLayerRangeProvider.fixed(
            minX = minX,
            maxX = maxX,
            minY = minY,
            maxY = maxY
        )
    }

    // pointSpacing harus > 0: xSpacing Vico = ukuran titik terbesar + pointSpacing.
    // Jika tidak ada titik anak dan pointSpacing = 0 maka xSpacing menjadi 0 dan
    // penempatan label sumbu-x Vico masuk loop tak berujung hingga OOM.
    val lineLayer = rememberLineCartesianLayer(
        lineProvider = lineProvider,
        rangeProvider = rangeProvider,
        pointSpacing = 8.dp
    )

    val axisLabelComponent = rememberAxisLabelComponent(
        color = TextSecondary,
        textSize = 11.sp
    )
    val axisTitleComponent = rememberAxisLabelComponent(
        color = TextSecondary,
        textSize = 11.sp
    )
    val axisLineComponent = rememberAxisLineComponent(
        fill = fill(Color(0xFFE4E7EC)),
        thickness = 1.dp
    )
    val axisGuidelineComponent = rememberAxisGuidelineComponent(
        fill = fill(Color(0xFFF0F1F4)),
        thickness = 1.dp
    )
    val valueFormatter = remember {
        CartesianValueFormatter { _, value, _ -> formatAxisValue(value) }
    }

    CartesianChartHost(
        chart = rememberCartesianChart(
            lineLayer,
            startAxis = VerticalAxis.rememberStart(
                line = axisLineComponent,
                label = axisLabelComponent,
                valueFormatter = valueFormatter,
                tick = null,
                guideline = axisGuidelineComponent,
                itemPlacer = remember(yStep) {
                    VerticalAxis.ItemPlacer.step({ yStep })
                }
            ),
            bottomAxis = HorizontalAxis.rememberBottom(
                line = axisLineComponent,
                label = axisLabelComponent,
                valueFormatter = valueFormatter,
                tick = null,
                guideline = null,
                itemPlacer = remember(xLabelSpacing) {
                    HorizontalAxis.ItemPlacer.aligned(spacing = { xLabelSpacing })
                },
                titleComponent = axisTitleComponent,
                title = chartData.xLabel
            ),
            getXStep = { xStep }
        ),
        modelProducer = modelProducer,
        scrollState = scrollState,
        animationSpec = null,
        modifier = modifier
            .fillMaxWidth()
            .height(CHART_HEIGHT_DP.dp)
            .padding(horizontal = 4.dp)
    )
}

@Composable
fun GrowthChartLegend(
    showHazZones: Boolean,
    modifier: Modifier = Modifier
) {
    if (showHazZones) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZoneLegendItem(color = ChartZoneNormalBorder, label = "Normal")
                ZoneLegendItem(color = ChartZoneStuntedBorder, label = "Pendek")
                ZoneLegendItem(color = ChartZoneSevereBorder, label = "Sangat Pendek")
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZoneLegendItem(color = ChartZoneTallBorder, label = "Tinggi")
                ChildLegendItem()
                ReferenceLegendItem()
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReferenceLegendItem()
                ChildLegendItem()
            }
            Text(
                text = "Zona warna dan skor HAZ ditampilkan pada grafik TB/U.",
                fontSize = 11.sp,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun ZoneLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color = color, shape = CircleShape)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextSecondary
        )
    }
}

@Composable
private fun ChildLegendItem() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color = ChartChildPoint, shape = CircleShape)
        )
        Text(
            text = "Data anak",
            fontSize = 11.sp,
            color = TextSecondary
        )
    }
}

@Composable
private fun ReferenceLegendItem() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 16.dp, height = 3.dp)
                .background(color = ChartReferenceMedian, shape = RoundedCornerShape(2.dp))
        )
        Text(
            text = "Kurva referensi WHO",
            fontSize = 11.sp,
            color = TextSecondary
        )
    }
}

private fun niceAxisStep(span: Double, targetIntervals: Int): Double {
    if (span <= 0.0 || !span.isFinite()) return 1.0
    val raw = span / targetIntervals.coerceAtLeast(1)
    val magnitude = 10.0.pow(floor(log10(raw)))
    val normalized = raw / magnitude
    val niceValue = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 2.5 -> 2.5
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return niceValue * magnitude
}

private fun formatAxisValue(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = value.roundToInt()
    return if (abs(value - rounded) < 0.05) {
        rounded.toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewLinechart() {
    Innovillage6thTheme {
        Column(
            Modifier
                .fillMaxSize()
                .background(PageBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BasicLineChart(
                chartData = provideMaleTbUsia2Year(),
                points = listOf(
                    ChartPoint(12.0, 76.0),
                    ChartPoint(18.0, 82.5),
                    ChartPoint(24.0, 87.1)
                ),
                latestPoint = ChartPoint(24.0, 87.1),
                showHazZones = true
            )
            GrowthChartLegend(showHazZones = true)
        }
    }
}
