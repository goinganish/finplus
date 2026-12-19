package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpenseEntry
import com.example.domain.BudgetHealthStatus
import com.example.domain.CategorySpendSlice
import com.example.domain.FinanceAnalytics
import com.example.domain.ReportPeriodMode
import com.example.domain.TrendBarPoint
import com.example.ui.FinanceDashboardState
import com.example.ui.components.AnimatedBudgetProgressBar
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: FinanceDashboardState,
    onSelectMode: (ReportPeriodMode) -> Unit,
    onSelectCustomRange: (Long, Long) -> Unit,
    onEditExpense: (ExpenseEntry) -> Unit
) {
    val report = state.periodReport
    val symbol = state.currencySymbol
    val catById = state.categories.associateBy { it.id }

    var showDateRangeDialog by remember { mutableStateOf(false) }
    var selectedSliceId by remember(report.rangeLabel) { mutableStateOf<String?>(null) }

    if (showDateRangeDialog) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = FinanceAnalytics.localMillisToUtcPickerMillis(report.startMillis),
            initialSelectedEndDateMillis = FinanceAnalytics.localMillisToUtcPickerMillis(report.endMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            onSelectCustomRange(
                                FinanceAnalytics.utcPickerMillisToLocalNoon(s),
                                FinanceAnalytics.utcPickerMillisToLocalNoon(e)
                            )
                        }
                        showDateRangeDialog = false
                    },
                    modifier = Modifier.testTag("confirm_date_range_btn")
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                title = {
                    Text(
                        text = "Select Report Range",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                },
                modifier = Modifier.height(460.dp)
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Spending Reports",
                    style = MaterialTheme.typography.headlineLarge
                )

                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_period_selector")
                ) {
                    val modes = listOf(
                        ReportPeriodMode.WEEKLY to "Weekly",
                        ReportPeriodMode.MONTHLY to "Monthly",
                        ReportPeriodMode.CUSTOM to "Custom"
                    )
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = state.reportFilter.mode == mode,
                            onClick = {
                                if (mode == ReportPeriodMode.CUSTOM) {
                                    showDateRangeDialog = true
                                } else {
                                    onSelectMode(mode)
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                            modifier = Modifier.testTag("report_mode_${mode.name.lowercase()}")
                        ) {
                            Text(label)
                        }
                    }
                }

                // Active date range chip (tappable to change custom dates)
                Surface(
                    onClick = { showDateRangeDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("custom_date_range_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Choose Date Range",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = report.rangeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 2x2 Summary KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReportKpiCard(
                        label = "Total Spent",
                        amountCents = report.totalSpentCents,
                        symbol = symbol,
                        accentColor = CoralDanger,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        label = "Period Income",
                        amountCents = report.totalIncomeCents,
                        symbol = symbol,
                        accentColor = EmeraldBright,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReportKpiCard(
                        label = "Net Cashflow",
                        amountCents = report.netCents,
                        symbol = symbol,
                        accentColor = if (report.netCents >= 0L) EmeraldBright else CoralDanger,
                        includeSign = true,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        label = "Daily Average",
                        amountCents = report.dailyAverageCents,
                        symbol = symbol,
                        accentColor = GoldAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Spending Trend Bar Chart
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Spending Trend",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${report.transactionCount} txns",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedSpendingBarChart(
                        points = report.trendPoints,
                        currencySymbol = symbol
                    )
                }
            }
        }

        // Category Breakdown Donut Chart + Budget vs Actual
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Category Breakdown",
                        style = MaterialTheme.typography.titleLarge
                    )

                    if (report.categorySlices.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No expenses in this period",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val activeSlice = report.categorySlices.firstOrNull { it.categoryId == selectedSliceId }
                        AnimatedDonutChart(
                            slices = report.categorySlices,
                            totalSpentCents = report.totalSpentCents,
                            activeSlice = activeSlice,
                            currencySymbol = symbol
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            report.categorySlices.forEach { slice ->
                                val isSelected = selectedSliceId == slice.categoryId
                                val ratio = if (slice.plannedLimitCents > 0L) {
                                    slice.spentCents.toFloat() / slice.plannedLimitCents.toFloat()
                                } else 0f
                                val status = when {
                                    slice.plannedLimitCents > 0L && ratio >= 1f -> BudgetHealthStatus.EXCEEDED
                                    slice.plannedLimitCents > 0L && ratio >= (state.settings.alertThresholdPercent / 100f) -> BudgetHealthStatus.NEAR_LIMIT
                                    else -> BudgetHealthStatus.HEALTHY
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.surfaceVariant
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            selectedSliceId = if (isSelected) null else slice.categoryId
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(slice.colorHex))
                                            )
                                            Text(
                                                text = slice.categoryName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "${FinanceAnalytics.formatCurrency(slice.spentCents, symbol)} (${slice.sharePercent.roundToInt()}%)",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = JetBrainsMonoFamily
                                            )
                                        )
                                    }
                                    if (slice.plannedLimitCents > 0L) {
                                        AnimatedBudgetProgressBar(
                                            usageRatio = ratio,
                                            status = status,
                                            height = 5.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Expenses in Selected Period
        if (report.topExpenses.isNotEmpty()) {
            item {
                Text(
                    text = "Top Expenses in Range",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            items(report.topExpenses, key = { it.id }) { expense ->
                ExpenseItemCard(
                    expense = expense,
                    category = catById[expense.categoryId],
                    currencySymbol = symbol,
                    onClick = { onEditExpense(expense) }
                )
            }
        }
    }
}

@Composable
private fun ReportKpiCard(
    label: String,
    amountCents: Long,
    symbol: String,
    accentColor: Color,
    includeSign: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedCurrencyText(
                amountCents = amountCents,
                currencySymbol = symbol,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                includeSign = includeSign
            )
        }
    }
}

@Composable
private fun AnimatedDonutChart(
    slices: List<CategorySpendSlice>,
    totalSpentCents: Long,
    activeSlice: CategorySpendSlice?,
    currencySymbol: String
) {
    var played by remember { mutableStateOf(false) }
    LaunchedEffect(slices) { played = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(190.dp)) {
            val strokeWidth = 26.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            var startAngle = -90f
            slices.forEach { slice ->
                val rawSweep = (slice.sharePercent / 100f) * 360f * sweepProgress
                val isHighlighted = activeSlice == null || activeSlice.categoryId == slice.categoryId
                drawArc(
                    color = Color(slice.colorHex).copy(alpha = if (isHighlighted) 1f else 0.28f),
                    startAngle = startAngle,
                    sweepAngle = (rawSweep - 2f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
                startAngle += rawSweep
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = activeSlice?.categoryName ?: "Total Spent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = FinanceAnalytics.formatCompactCurrency(
                    activeSlice?.spentCents ?: totalSpentCents,
                    currencySymbol
                ),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                )
            )
            if (activeSlice != null) {
                Text(
                    text = "${activeSlice.sharePercent.roundToInt()}% of spend",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(activeSlice.colorHex)
                )
            }
        }
    }
}

@Composable
private fun AnimatedSpendingBarChart(
    points: List<TrendBarPoint>,
    currencySymbol: String
) {
    if (points.isEmpty()) return
    val maxVal = points.maxOf { it.amountCents }.coerceAtLeast(100L)
    val avgVal = points.map { it.amountCents }.average().toLong()

    var played by remember { mutableStateOf(false) }
    LaunchedEffect(points) { played = true }
    val barScale by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "bar_scale"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val todayColor = GoldAccent
    val guideColor = MaterialTheme.colorScheme.outline

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
        ) {
            val count = points.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.52f).coerceAtMost(32.dp.toPx())
            val chartHeight = size.height - 12.dp.toPx()

            // Dashed average line
            if (avgVal > 0L) {
                val avgY = chartHeight * (1f - (avgVal.toFloat() / maxVal.toFloat()))
                drawLine(
                    color = guideColor,
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }

            points.forEachIndexed { idx, pt ->
                val ratio = (pt.amountCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * barScale
                val barHeight = (chartHeight * ratio).coerceAtLeast(if (pt.amountCents > 0L) 8.dp.toPx() else 4.dp.toPx())
                val left = (idx * slotWidth) + (slotWidth - barWidth) / 2f
                val top = chartHeight - barHeight
                val color = when {
                    pt.amountCents == 0L -> guideColor.copy(alpha = 0.35f)
                    pt.isToday -> todayColor
                    else -> primaryColor
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEach { pt ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pt.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (pt.isToday) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                    Text(
                        text = if (pt.amountCents > 0L) FinanceAnalytics.formatCompactCurrency(pt.amountCents, currencySymbol) else "-",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
