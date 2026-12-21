package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavingsWinsSummary
import com.example.data.model.BudgetCategory
import com.example.data.model.ExpenseEntry
import com.example.domain.BudgetHealthStatus
import com.example.domain.CategoryBudgetSummary
import com.example.domain.FinanceAnalytics
import com.example.domain.SavingsIntelligence
import com.example.domain.TipTone
import com.example.ui.FinanceDashboardState
import com.example.ui.components.AnimatedBudgetProgressBar
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.components.CategoryAvatar
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestMid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintGlow
import kotlin.math.roundToInt

@Composable
fun OverviewScreen(
    state: FinanceDashboardState,
    savingsWins: SavingsWinsSummary,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onAddIncomeClick: () -> Unit,
    onOpenOcrScanner: () -> Unit,
    onOpenSavingsTab: () -> Unit,
    onOpenInvestmentsTab: () -> Unit,
    onOpenPurchaseAdvisor: () -> Unit,
    onOpenDailyReport: () -> Unit,
    onOpenBudgetPlanner: () -> Unit,
    onEditExpense: (ExpenseEntry) -> Unit
) {
    val symbol = state.currencySymbol
    val catById = state.categories.associateBy { it.id }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("overview_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting & 9 PM Report shortcut
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back,",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = state.settings.displayName.substringBefore(" "),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onOpenDailyReport,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("open_daily_report_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Open Daily Report",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Daily Report",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Notification permission banner if not granted on Android 13+
        if (!hasNotificationPermission) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Budget & 9 PM Alerts",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Get warned near budget limits and receive your nightly report.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        FilledTonalButton(
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier.testTag("enable_notifications_banner_btn")
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        // Editorial Deep Emerald Hero Cashflow Card
        item {
            HeroCashflowCard(
                monthlyIncomeCents = state.monthlyPlannedIncomeCents,
                monthlySpentCents = state.monthlyTotalSpentCents,
                monthlyReservedWealthCents = state.monthlyAutoSavedCents + state.investmentSummary.monthlyDirectAssetBuysCents,
                remainingCents = state.monthlyRemainingCents,
                safeToSpendTodayCents = state.savingsIntelligence.safeToSpendTodayCents,
                todaySpentCents = state.dailyDigest.todaySpentCents,
                currencySymbol = symbol
            )
        }

        // Quick Action Row (Log Expense, Scan Bill/PDF, Add Income)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Add,
                    label = "Expense",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = onAddExpenseClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_expense_tile")
                )
                QuickActionTile(
                    icon = Icons.Rounded.DocumentScanner,
                    label = "Scan Doc",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onOpenOcrScanner,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_scan_doc_tile")
                )
                QuickActionTile(
                    icon = Icons.Rounded.TrendingUp,
                    label = "Income",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onAddIncomeClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_income_tile")
                )
            }
        }

        // Dual Wealth & Assets Strip (Savings Account + Investments IFRS Assets)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenSavingsTab,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_savings_vault_strip")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Savings,
                                    contentDescription = "Savings Account",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Savings Vault",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = FinanceAnalytics.formatCompactCurrency(state.savingsAccountBalanceCents, symbol),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.settings.autoSaveEnabled) {
                                "${state.settings.autoSavePercent}% auto-save ON"
                            } else {
                                "Auto-save paused"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val invSummary = state.investmentSummary
                Surface(
                    onClick = onOpenInvestmentsTab,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_investments_strip")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4F46E5).copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = "Investments Account",
                                    tint = Color(0xFF4F46E5),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Investments",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = FinanceAnalytics.formatCompactCurrency(invSummary.totalFairValueCents, symbol),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFF4F46E5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                invSummary.totalCostBasisCents > 0L -> {
                                    val sign = if (invSummary.roiPercent >= 0f) "+" else ""
                                    "IFRS • ${sign}${invSummary.roiPercent.roundToInt()}% ROI"
                                }
                                else -> "IFRS Asset Account"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (invSummary.unrealizedGainCents < 0L) CoralDanger else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // "Can I Afford This?" Pre-Purchase Smart Check Banner
        item {
            SmartSpendCheckBanner(
                safeToSpendTodayCents = state.savingsIntelligence.safeToSpendTodayCents,
                monthlySkippedSavedCents = savingsWins.monthlySavedCents,
                currencySymbol = symbol,
                onClick = onOpenPurchaseAdvisor
            )
        }

        // Savings Intelligence & Smart Pace Card
        if (state.monthlyPlannedIncomeCents > 0L) {
            item {
                SavingsIntelligenceCard(
                    intel = state.savingsIntelligence,
                    savingsWins = savingsWins,
                    currencySymbol = symbol
                )
            }
        }

        // Active Budget Warning Banner (Near Limit or Exceeded)
        item {
            AnimatedVisibility(
                visible = state.alertSummaries.isNotEmpty(),
                enter = fadeIn() + expandVertically()
            ) {
                BudgetAlertStrip(
                    alerts = state.alertSummaries,
                    currencySymbol = symbol,
                    onViewBudget = onOpenBudgetPlanner
                )
            }
        }

        // Prompt to add first recurring salary if income is 0
        if (state.monthlyPlannedIncomeCents == 0L) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Start with your Income",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Add your recurring salary or manual income so FinPulse can automatically compute your percentage category budgets and daily safe-spend limit.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onAddIncomeClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("setup_income_cta")
                        ) {
                            Text("Set Up Income")
                        }
                    }
                }
            }
        }

        // Top Budget Categories Health Snapshot
        if (state.categorySummaries.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Budget Pulse",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(
                        onClick = onOpenBudgetPlanner,
                        modifier = Modifier.testTag("manage_budget_link")
                    ) {
                        Text("Plan %")
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val topCats = state.categorySummaries
                            .sortedByDescending { it.usagePercent }
                            .take(4)

                        topCats.forEach { summary ->
                            BudgetPulseRow(summary = summary, symbol = symbol)
                        }
                    }
                }
            }
        }

        // Recent Daily Expenses Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Expenses",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${state.expenses.size} total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (state.expenses.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No expenses logged yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tap + Expense to record your first spend. FinPulse learns your merchants automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.expenses.take(15), key = { it.id }) { expense ->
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
private fun HeroCashflowCard(
    monthlyIncomeCents: Long,
    monthlySpentCents: Long,
    monthlyReservedWealthCents: Long,
    remainingCents: Long,
    safeToSpendTodayCents: Long,
    todaySpentCents: Long,
    currencySymbol: String
) {
    val spendRatio = if (monthlyIncomeCents > 0L) {
        ((monthlySpentCents + monthlyReservedWealthCents).toFloat() / monthlyIncomeCents.toFloat()).coerceIn(0f, 1.2f)
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(ForestDeep, ForestMid, Color(0xFF0A3A2E))
                )
            )
    ) {
        // Subtle ambient radial accent circles
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = EmeraldBright.copy(alpha = 0.14f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.92f, size.height * 0.12f)
            )
            drawCircle(
                color = GoldBright.copy(alpha = 0.08f),
                radius = size.width * 0.30f,
                center = Offset(size.width * 0.1f, size.height * 0.95f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MONTHLY SAFE BALANCE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MintGlow
                )
                Surface(
                    color = if (safeToSpendTodayCents < 0L) CoralDanger.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = when {
                            monthlyIncomeCents <= 0L ->
                                "Today: ${FinanceAnalytics.formatCompactCurrency(todaySpentCents, currencySymbol)}"
                            safeToSpendTodayCents >= 0L ->
                                "Safe today: ${FinanceAnalytics.formatCompactCurrency(safeToSpendTodayCents, currencySymbol)}"
                            else ->
                                "Over today: ${FinanceAnalytics.formatCompactCurrency(-safeToSpendTodayCents, currencySymbol)}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            AnimatedCurrencyText(
                amountCents = remainingCents,
                currencySymbol = currencySymbol,
                style = MaterialTheme.typography.displayLarge,
                color = if (remainingCents < 0L) Color(0xFFFCA5A5) else Color.White
            )

            // Progress bar of monthly income used
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimatedBudgetProgressBar(
                    usageRatio = spendRatio,
                    status = when {
                        spendRatio >= 1f -> BudgetHealthStatus.EXCEEDED
                        spendRatio >= 0.8f -> BudgetHealthStatus.NEAR_LIMIT
                        else -> BudgetHealthStatus.HEALTHY
                    },
                    trackColor = Color.White.copy(alpha = 0.15f),
                    height = 7.dp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Monthly Income",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA7D4C8)
                        )
                        AnimatedCurrencyText(
                            amountCents = monthlyIncomeCents,
                            currencySymbol = currencySymbol,
                            style = MaterialTheme.typography.titleMedium,
                            color = MintGlow
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (monthlyReservedWealthCents > 0L) {
                                "Spent (+${FinanceAnalytics.formatCompactCurrency(monthlyReservedWealthCents, currencySymbol)} saved/inv)"
                            } else {
                                "Spent This Month"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA7D4C8)
                        )
                        AnimatedCurrencyText(
                            amountCents = monthlySpentCents,
                            currencySymbol = currencySymbol,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp,
        modifier = modifier.height(56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BudgetAlertStrip(
    alerts: List<CategoryBudgetSummary>,
    currencySymbol: String,
    onViewBudget: () -> Unit
) {
    val hasExceeded = alerts.any { it.status == BudgetHealthStatus.EXCEEDED }
    val bgColor = if (hasExceeded) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
    val fgColor = if (hasExceeded) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Surface(
        onClick = onViewBudget,
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_alert_strip")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(fgColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "Budget Alert",
                    tint = fgColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasExceeded) "Budget Limit Exceeded" else "Approaching Budget Limit",
                    style = MaterialTheme.typography.titleSmall,
                    color = fgColor,
                    fontWeight = FontWeight.Bold
                )
                val first = alerts.first()
                val moreText = if (alerts.size > 1) " +${alerts.size - 1} more" else ""
                Text(
                    text = "${first.category.name}: ${FinanceAnalytics.formatCurrency(first.spentCents, currencySymbol)} / ${FinanceAnalytics.formatCurrency(first.plannedLimitCents, currencySymbol)} (${first.usagePercent.roundToInt()}%)$moreText",
                    style = MaterialTheme.typography.bodySmall,
                    color = fgColor.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun BudgetPulseRow(
    summary: CategoryBudgetSummary,
    symbol: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                CategoryAvatar(
                    iconKey = summary.category.iconKey,
                    colorHex = summary.category.colorHex,
                    size = 34.dp
                )
                Column {
                    Text(
                        text = summary.category.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.category.allocationPercent}% of income",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${FinanceAnalytics.formatCurrency(summary.spentCents, symbol)} / ${FinanceAnalytics.formatCompactCurrency(summary.plannedLimitCents, symbol)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                    color = when (summary.status) {
                        BudgetHealthStatus.EXCEEDED -> CoralDanger
                        BudgetHealthStatus.NEAR_LIMIT -> GoldAccent
                        BudgetHealthStatus.HEALTHY -> MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    text = "${summary.usagePercent.roundToInt()}% used",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        AnimatedBudgetProgressBar(
            usageRatio = summary.usagePercent / 100f,
            status = summary.status,
            height = 6.dp
        )
    }
}

@Composable
fun ExpenseItemCard(
    expense: ExpenseEntry,
    category: BudgetCategory?,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("expense_card_${expense.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryAvatar(
                iconKey = category?.iconKey ?: "category",
                colorHex = category?.colorHex ?: 0xFF14B8A6L,
                size = 44.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${expense.categoryName} • ${FinanceAnalytics.formatShortDate(expense.dateEpochMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (expense.autoCategorized) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Auto categorized by Smart Rule",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            Text(
                text = "-${FinanceAnalytics.formatCurrency(expense.amountCents, currencySymbol)}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SmartSpendCheckBanner(
    safeToSpendTodayCents: Long,
    monthlySkippedSavedCents: Long,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("open_purchase_advisor_btn")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Savings,
                    contentDescription = "Can I Afford This",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Can I Afford This?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = if (monthlySkippedSavedCents > 0L) {
                        "Check before buying • Saved ${FinanceAnalytics.formatCompactCurrency(monthlySkippedSavedCents, currencySymbol)} by skipping this month"
                    } else if (safeToSpendTodayCents > 0L) {
                        "Test any purchase against your ${FinanceAnalytics.formatCompactCurrency(safeToSpendTodayCents, currencySymbol)} safe daily cap"
                    } else {
                        "Evaluate how a purchase impacts your budget & savings goal"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SavingsIntelligenceCard(
    intel: SavingsIntelligence,
    savingsWins: SavingsWinsSummary,
    currencySymbol: String
) {
    val badgeColor = when {
        intel.healthScore >= 85 -> MaterialTheme.colorScheme.primaryContainer
        intel.healthScore >= 68 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        intel.healthScore >= 45 -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val badgeFg = when {
        intel.healthScore >= 68 -> MaterialTheme.colorScheme.onPrimaryContainer
        intel.healthScore >= 45 -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_intelligence_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Savings & Smart Pace",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeColor
                ) {
                    Text(
                        text = "${intel.healthScore}/100 • ${intel.healthLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SavingsMetricPill(
                    label = "Projected Save",
                    value = FinanceAnalytics.formatCompactCurrency(
                        intel.projectedMonthEndSavingsCents,
                        currencySymbol
                    ),
                    sub = "${intel.projectedSavingsRatePercent.roundToInt()}% of income",
                    valueColor = if (intel.projectedMonthEndSavingsCents >= intel.plannedSavingsTargetCents) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        CoralDanger
                    },
                    modifier = Modifier.weight(1f)
                )
                SavingsMetricPill(
                    label = "No-Spend Days",
                    value = "${intel.noSpendDaysThisMonth}/${intel.daysElapsedInMonth}",
                    sub = "this month",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SavingsMetricPill(
                    label = if (savingsWins.monthlySavedCents > 0L) "Smart Saves" else "Savings Goal",
                    value = if (savingsWins.monthlySavedCents > 0L) {
                        FinanceAnalytics.formatCompactCurrency(savingsWins.monthlySavedCents, currencySymbol)
                    } else {
                        FinanceAnalytics.formatCompactCurrency(intel.plannedSavingsTargetCents, currencySymbol)
                    },
                    sub = if (savingsWins.monthlySavedCents > 0L) {
                        "${savingsWins.monthlySkippedCount} skipped"
                    } else {
                        "${intel.daysRemainingInMonth}d left"
                    },
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (intel.tips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    intel.tips.forEach { tip ->
                        val (tipBg, tipFg, tipIcon) = when (tip.tone) {
                            TipTone.POSITIVE -> Triple(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                Icons.Rounded.CheckCircle
                            )
                            TipTone.CAUTION -> Triple(
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                Icons.Rounded.Lightbulb
                            )
                            TipTone.WARNING -> Triple(
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.onErrorContainer,
                                Icons.Rounded.WarningAmber
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tipBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = tipIcon,
                                    contentDescription = null,
                                    tint = tipFg,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tip.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tipFg
                                    )
                                    Text(
                                        text = tip.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tipFg.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingsMetricPill(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
