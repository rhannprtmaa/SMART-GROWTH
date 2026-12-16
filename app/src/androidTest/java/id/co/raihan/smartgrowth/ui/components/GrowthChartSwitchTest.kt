package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.co.raihan.smartgrowth.data.model.ChartPoint
import id.co.raihan.smartgrowth.data.model.ChartType
import id.co.raihan.smartgrowth.data.model.Gender
import id.co.raihan.smartgrowth.ui.screen.detail.provideChartData
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GrowthChartSwitchTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(
        pointsByType: Map<ChartType, List<ChartPoint>>,
        switches: List<ChartType>
    ) {
        composeRule.setContent {
            Innovillage6thTheme {
                var selected by remember { mutableStateOf(ChartType.TB_USIA) }
                Column {
                    ChartType.entries.forEach { type ->
                        Button(
                            onClick = { selected = type },
                            modifier = Modifier.testTag("chip-${type.name}")
                        ) {
                            Text(type.name)
                        }
                    }
                    val points = pointsByType[selected].orEmpty()
                    BasicLineChart(
                        chartData = provideChartData(Gender.Male, selected),
                        points = points,
                        latestPoint = points.lastOrNull(),
                        showHazZones = selected == ChartType.TB_USIA
                    )
                }
            }
        }
        repeat(3) {
            switches.forEach { type ->
                composeRule.onNodeWithTag("chip-${type.name}").performClick()
                composeRule.waitForIdle()
            }
        }
    }

    @Test
    fun switchingAllChips_withCompletePoints_doesNotCrash() {
        val points = mapOf(
            ChartType.BB_TB to listOf(ChartPoint(75.0, 8.5), ChartPoint(81.0, 10.5)),
            ChartType.BB_USIA to listOf(ChartPoint(12.0, 8.2), ChartPoint(24.0, 10.5)),
            ChartType.TB_USIA to listOf(ChartPoint(12.0, 74.0), ChartPoint(24.0, 81.0)),
            ChartType.LK_USIA to listOf(ChartPoint(12.0, 45.0), ChartPoint(24.0, 48.0)),
        )
        setContent(
            pointsByType = points,
            switches = ChartType.entries
        )
        composeRule.onNodeWithTag("chip-TB_USIA").assertIsDisplayed()
    }

    @Test
    fun switchingAllChips_withEmptyPoints_doesNotCrash() {
        setContent(
            pointsByType = emptyMap(),
            switches = ChartType.entries + listOf(
                ChartType.TB_USIA,
                ChartType.LK_USIA,
                ChartType.BB_TB,
                ChartType.BB_USIA,
            )
        )
        composeRule.onNodeWithTag("chip-BB_USIA").assertIsDisplayed()
    }
}
