package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InvestmentAssetClass
import com.example.data.model.InvestmentEntry
import com.example.data.model.InvestmentEntryType
import com.example.domain.AssetClassAllocation
import com.example.domain.FinanceAnalytics
import com.example.domain.InvestmentPortfolioSummary
import com.example.ui.FinanceDashboardState
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintGlow
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val IndigoAccent = Color(0xFF4F46E5)
private val IndigoGlow = Color(0xFF818CF8)
private val IndigoDeep = Color(0xFF131B3A)
private val IndigoMid = Color(0xFF1E2959)

private fun parseInvestmentAmountCents(raw: String, allowZero: Boolean = false): Long? {
    val clean = raw.replace(",", "").trim()
    val value = clean.toDoubleOrNull() ?: return null
    if (value < 0.0 || value > 1_000_000_000.0) return null
    val cents = (value * 100.0).roundToLong()
    return if (allowZero) cents.takeIf { it >= 0L } else cents.takeIf { it > 0L }
}

@Composable
fun InvestmentsAccountContent(
    state: FinanceDashboardState,
    onSaveInvestment: (
        id: String?,
        title: String,
        assetClass: InvestmentAssetClass,
        entryType: InvestmentEntryType,
        amountCents: Long,
        currentValueCents: Long,
        dateEpochMillis: Long,
        note: String?,
        recordAsExpense: Boolean
    ) -> Unit,
    onDeleteInvestment: (String) -> Unit,
    onOpenOcrScanner: () -> Unit
) {
    val symbol = state.currencySymbol
    val summary = state.investmentSummary
    val hasInvestmentsCategory = remember(state.categories) {
        state.categories.any { FinanceAnalytics.isInvestmentCategory(it) }
    }

    var sheetInitialType by remember { mutableStateOf<InvestmentEntryType?>(null) }
    var editingEntry by remember { mutableStateOf<InvestmentEntry?>(null) }
    var showIfrsGuide by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("investments_account_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Screen Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Investment Account",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "IFRS Asset Ledger & Capitalized Investments",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IndigoAccent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "IFRS • IAS 7",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = IndigoAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Investment Portfolio Hero Card
        item {
            InvestmentHeroCard(
                summary = summary,
                combinedNetWealthCents = state.combinedNetWealthCents,
                currencySymbol = symbol
            )
        }

        // Quick Actions Row: Buy Asset, Dividend, Scan Slip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InvestmentActionTile(
                    icon = Icons.Rounded.Add,
                    label = "Buy Asset",
                    containerColor = IndigoAccent,
                    contentColor = Color.White,
                    onClick = {
                        editingEntry = null
                        sheetInitialType = InvestmentEntryType.ASSET_BUY
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("invest_buy_asset_btn")
                )
                InvestmentActionTile(
                    icon = Icons.Rounded.Payments,
                    label = "Dividend",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        editingEntry = null
                        sheetInitialType = InvestmentEntryType.DIVIDEND_GAIN
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("invest_dividend_btn")
                )
                InvestmentActionTile(
                    icon = Icons.Rounded.DocumentScanner,
                    label = "Scan Slip",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onOpenOcrScanner,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("invest_scan_slip_btn")
                )
            }
        }

        // Asset Allocation Breakdown (IFRS 9 / IAS 40 Classes)
        if (summary.allocations.isNotEmpty()) {
            item {
                AssetAllocationCard(
                    allocations = summary.allocations,
                    currencySymbol = symbol
                )
            }
        }

        // International Accounting Rules Guide (Collapsible)
        item {
            IfrsRulesInfoCard(
                expanded = showIfrsGuide,
                onToggle = { showIfrsGuide = !showIfrsGuide }
            )
        }

        // Holdings & Activity Ledger Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Holdings & Transactions",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${state.investmentEntries.size} entries",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (state.investmentEntries.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = IndigoAccent,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Start Your Investment Ledger",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Record direct asset purchases (IAS 7) or log expenses under the Investments category to automatically capitalize them into Net Worth Assets.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.investmentEntries, key = { it.id }) { entry ->
                InvestmentLedgerRow(
                    entry = entry,
                    currencySymbol = symbol,
                    onClick = {
                        editingEntry = entry
                        sheetInitialType = entry.entryTypeEnum()
                    }
                )
            }
        }
    }

    sheetInitialType?.let { initialType ->
        AddEditInvestmentSheet(
            editingEntry = editingEntry,
            initialEntryType = initialType,
            hasInvestmentsCategory = hasInvestmentsCategory,
            currencySymbol = symbol,
            onSave = { id, title, assetClass, entryType, amountCents, currentValueCents, dateMillis, note, recordAsExpense ->
                onSaveInvestment(
                    id,
                    title,
                    assetClass,
                    entryType,
                    amountCents,
                    currentValueCents,
                    dateMillis,
                    note,
                    recordAsExpense
                )
            },
            onDelete = if (editingEntry != null && editingEntry?.entryTypeEnum() != InvestmentEntryType.EXPENSE_LINKED) {
                { onDeleteInvestment(editingEntry!!.id) }
            } else null,
            onDismiss = {
                sheetInitialType = null
                editingEntry = null
            }
        )
    }
}

@Composable
private fun InvestmentHeroCard(
    summary: InvestmentPortfolioSummary,
    combinedNetWealthCents: Long,
    currencySymbol: String
) {
    val gainPositive = summary.unrealizedGainCents >= 0L
    val roiLabel = if (summary.totalCostBasisCents > 0L) {
        val sign = if (summary.roiPercent >= 0f) "+" else ""
        String.format(Locale.US, "%s%.1f%% ROI", sign, summary.roiPercent)
    } else {
        "Mark-to-Market"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(IndigoDeep, IndigoMid, ForestDeep)
                )
            )
            .testTag("investments_hero_card")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = IndigoGlow.copy(alpha = 0.22f),
                radius = size.width * 0.44f,
                center = Offset(size.width * 0.90f, size.height * 0.14f)
            )
            drawCircle(
                color = GoldBright.copy(alpha = 0.10f),
                radius = size.width * 0.30f,
                center = Offset(size.width * 0.08f, size.height * 0.92f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = Color(0xFFC7D2FE),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "INVESTMENT ASSETS (FAIR VALUE)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFC7D2FE)
                    )
                }
                Surface(
                    color = if (gainPositive) EmeraldBright.copy(alpha = 0.22f) else CoralDanger.copy(alpha = 0.26f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = roiLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (gainPositive) MintGlow else Color(0xFFFCA5A5),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            AnimatedCurrencyText(
                amountCents = summary.totalFairValueCents,
                currencySymbol = currencySymbol,
                style = MaterialTheme.typography.displayLarge,
                color = Color.White
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Cost Basis (Invested)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB8C4EC)
                    )
                    AnimatedCurrencyText(
                        amountCents = summary.totalCostBasisCents,
                        currencySymbol = currencySymbol,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "+${FinanceAnalytics.formatCompactCurrency(summary.monthlyTotalInvestedCents, currencySymbol)} this month",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA5B4FC)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Unrealized Gain / Yield",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB8C4EC)
                    )
                    Text(
                        text = FinanceAnalytics.formatCurrency(
                            amountCents = summary.unrealizedGainCents,
                            symbol = currencySymbol,
                            includeSign = true
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (gainPositive) MintGlow else Color(0xFFFCA5A5)
                    )
                    Text(
                        text = if (summary.totalDividendsCents > 0L) {
                            "Incl. ${FinanceAnalytics.formatCompactCurrency(summary.totalDividendsCents, currencySymbol)} yield"
                        } else {
                            "IFRS 9 Fair Value"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA5B4FC)
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total Net Wealth (Savings + Investments)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFC7D2FE)
                )
                Text(
                    text = FinanceAnalytics.formatCurrency(combinedNetWealthCents, currencySymbol),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MintGlow
                )
            }
        }
    }
}

@Composable
private fun InvestmentActionTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp,
        modifier = modifier.height(54.dp)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AssetAllocationCard(
    allocations: List<AssetClassAllocation>,
    currencySymbol: String
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("investment_allocation_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Asset Allocation",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${allocations.size} asset class${if (allocations.size == 1) "" else "es"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Segmented horizontal bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                allocations.forEach { alloc ->
                    val weight = alloc.sharePercent.coerceAtLeast(2f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .background(Color(alloc.assetClass.colorHex))
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                allocations.forEach { alloc ->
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
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(alloc.assetClass.colorHex))
                            )
                            Column {
                                Text(
                                    text = alloc.assetClass.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = alloc.assetClass.ifrsTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = FinanceAnalytics.formatCurrency(alloc.fairValueCents, currencySymbol),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "${alloc.sharePercent.roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IfrsRulesInfoCard(
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ifrs_rules_info_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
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
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(IndigoAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalance,
                            contentDescription = null,
                            tint = IndigoAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "International Accounting Rules (IFRS)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Asset Account (IAS 7) & Capitalized Expense modes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse IFRS guide" else "Expand IFRS guide",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    IfrsRuleBullet(
                        title = "1. Asset Account (IAS 7 Investing Outflow)",
                        body = "Direct purchases build your Net Worth Assets and deduct from Monthly Safe Balance without inflating Living Expenses or triggering 10% expense auto-save."
                    )
                    IfrsRuleBullet(
                        title = "2. Investment via Expense Category",
                        body = "Any expense logged under the Investments category counts toward your % budget AND automatically capitalizes here with zero double-counting."
                    )
                    IfrsRuleBullet(
                        title = "3. Fair Value Mark-to-Market (IFRS 9)",
                        body = "Tap any holding below anytime to update its current market value and track unrealized gains, dividends, and ROI."
                    )
                }
            }
        }
    }
}

@Composable
private fun IfrsRuleBullet(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = IndigoAccent
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InvestmentLedgerRow(
    entry: InvestmentEntry,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val assetClass = entry.assetClassEnum()
    val entryType = entry.entryTypeEnum()
    val accent = Color(assetClass.colorHex)
    val icon = when (entryType) {
        InvestmentEntryType.ASSET_BUY, InvestmentEntryType.EXPENSE_LINKED -> Icons.Rounded.TrendingUp
        InvestmentEntryType.DIVIDEND_GAIN -> Icons.Rounded.ArrowDownward
        InvestmentEntryType.ASSET_SELL -> Icons.Rounded.ArrowUpward
    }
    val deltaCents = entry.unrealizedGainCents()
    val showDelta = (entryType == InvestmentEntryType.ASSET_BUY || entryType == InvestmentEntryType.EXPENSE_LINKED) &&
        deltaCents != 0L

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("investment_entry_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = assetClass.label,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = entryType.accountingBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${assetClass.label} • ${FinanceAnalytics.formatShortDate(entry.dateEpochMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                val signedDisplay = when (entryType) {
                    InvestmentEntryType.ASSET_SELL -> -entry.currentValueCents
                    else -> entry.currentValueCents
                }
                Text(
                    text = FinanceAnalytics.formatCurrency(
                        amountCents = signedDisplay,
                        symbol = currencySymbol,
                        includeSign = entryType == InvestmentEntryType.DIVIDEND_GAIN || entryType == InvestmentEntryType.ASSET_SELL
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = when (entryType) {
                        InvestmentEntryType.ASSET_SELL -> CoralDanger
                        InvestmentEntryType.DIVIDEND_GAIN -> EmeraldBright
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                if (showDelta) {
                    Text(
                        text = FinanceAnalytics.formatCurrency(
                            amountCents = deltaCents,
                            symbol = currencySymbol,
                            includeSign = true
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (deltaCents >= 0L) EmeraldBright else CoralDanger
                    )
                } else if (entryType == InvestmentEntryType.ASSET_BUY || entryType == InvestmentEntryType.EXPENSE_LINKED) {
                    Text(
                        text = "Tap to revalue",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditInvestmentSheet(
    editingEntry: InvestmentEntry?,
    initialEntryType: InvestmentEntryType,
    hasInvestmentsCategory: Boolean,
    currencySymbol: String,
    onSave: (
        id: String?,
        title: String,
        assetClass: InvestmentAssetClass,
        entryType: InvestmentEntryType,
        amountCents: Long,
        currentValueCents: Long,
        dateEpochMillis: Long,
        note: String?,
        recordAsExpense: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isExpenseLinked = editingEntry?.entryTypeEnum() == InvestmentEntryType.EXPENSE_LINKED

    var entryType by remember {
        mutableStateOf(editingEntry?.entryTypeEnum() ?: initialEntryType)
    }
    var assetClass by remember {
        mutableStateOf(editingEntry?.assetClassEnum() ?: InvestmentAssetClass.EQUITIES)
    }
    var titleText by remember { mutableStateOf(editingEntry?.title ?: "") }
    var costAmountText by remember {
        mutableStateOf(
            editingEntry?.let { String.format(Locale.US, "%.2f", it.amountCents / 100.0) } ?: ""
        )
    }
    var fairValueText by remember {
        mutableStateOf(
            editingEntry?.let { String.format(Locale.US, "%.2f", it.currentValueCents / 100.0) } ?: ""
        )
    }
    var userEditedFairValue by remember {
        mutableStateOf(editingEntry != null && editingEntry.currentValueCents != editingEntry.amountCents)
    }
    var recordAsExpense by remember { mutableStateOf(false) }
    var dateMillis by remember {
        mutableLongStateOf(editingEntry?.dateEpochMillis ?: System.currentTimeMillis())
    }
    var noteText by remember { mutableStateOf(editingEntry?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(
            initialSelectedDateMillis = FinanceAnalytics.localMillisToUtcPickerMillis(dateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let {
                        dateMillis = FinanceAnalytics.utcPickerMillisToLocalNoon(it)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = dpState) }
    }

    val parsedCostCents = parseInvestmentAmountCents(costAmountText, allowZero = false)
    val effectiveFairValueText = if (userEditedFairValue || editingEntry != null) fairValueText else costAmountText
    val parsedFairValueCents = parseInvestmentAmountCents(
        effectiveFairValueText,
        allowZero = entryType == InvestmentEntryType.ASSET_BUY || entryType == InvestmentEntryType.EXPENSE_LINKED
    )
    val canSave = parsedCostCents != null && parsedFairValueCents != null && titleText.trim().isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        editingEntry != null -> "Update Holding (IFRS 9)"
                        entryType == InvestmentEntryType.DIVIDEND_GAIN -> "Log Dividend / Yield"
                        entryType == InvestmentEntryType.ASSET_SELL -> "Record Asset Disposal"
                        else -> "Add Investment Asset"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
                if (onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("delete_investment_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
            }

            if (isExpenseLinked) {
                Surface(
                    color = IndigoAccent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = IndigoAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Linked to an Investments expense. You can update its Fair Market Value (IFRS 9), Asset Class, or Note here. To edit Cost Basis or delete, update the original expense.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Transaction Type selector when creating new
            if (editingEntry == null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        InvestmentEntryType.ASSET_BUY to "Buy Asset",
                        InvestmentEntryType.DIVIDEND_GAIN to "Dividend / Yield",
                        InvestmentEntryType.ASSET_SELL to "Sell / Disposal"
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = entryType == type,
                            onClick = { entryType = type },
                            label = { Text(label) },
                            modifier = Modifier.testTag("invest_type_${type.name.lowercase()}")
                        )
                    }
                }
            }

            // IFRS Asset Class Selector
            Text(
                text = "IFRS Asset Class",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(InvestmentAssetClass.entries, key = { it.name }) { cls ->
                    FilterChip(
                        selected = assetClass == cls,
                        onClick = { assetClass = cls },
                        label = { Text(cls.label) },
                        modifier = Modifier.testTag("invest_class_${cls.name.lowercase()}")
                    )
                }
            }

            // Asset / Security Title
            OutlinedTextField(
                value = titleText,
                onValueChange = { if (it.length <= 120) titleText = it },
                enabled = !isExpenseLinked,
                label = { Text("Asset, Fund, or Ticker Name") },
                placeholder = { Text("e.g., S&P 500 ETF, Monthly SIP, Gold Bond") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_title_input")
            )

            // Cost Basis / Transaction Amount
            OutlinedTextField(
                value = costAmountText,
                onValueChange = { input ->
                    if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        costAmountText = input
                        if (!userEditedFairValue && editingEntry == null) {
                            fairValueText = input
                        }
                    }
                },
                enabled = !isExpenseLinked,
                label = {
                    Text(
                        when (entryType) {
                            InvestmentEntryType.DIVIDEND_GAIN -> "Dividend / Yield Received ($currencySymbol)"
                            InvestmentEntryType.ASSET_SELL -> "Sale / Disposal Amount ($currencySymbol)"
                            else -> "Cost Basis / Amount Invested ($currencySymbol)"
                        }
                    )
                },
                prefix = { Text(currencySymbol, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold) },
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_cost_input")
            )

            // IFRS 9 Fair Market Value field (shown for holdings buys & edits)
            if (entryType == InvestmentEntryType.ASSET_BUY || entryType == InvestmentEntryType.EXPENSE_LINKED) {
                OutlinedTextField(
                    value = effectiveFairValueText,
                    onValueChange = { input ->
                        if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            userEditedFairValue = true
                            fairValueText = input
                        }
                    },
                    label = { Text("Current Fair Market Value ($currencySymbol) • IFRS 9") },
                    prefix = { Text(currencySymbol, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold) },
                    supportingText = {
                        if (parsedCostCents != null && parsedFairValueCents != null && parsedFairValueCents != parsedCostCents) {
                            val diff = parsedFairValueCents - parsedCostCents
                            Text(
                                text = "Unrealized P&L: ${FinanceAnalytics.formatCurrency(diff, currencySymbol, includeSign = true)}",
                                color = if (diff >= 0L) EmeraldBright else CoralDanger,
                                fontFamily = JetBrainsMonoFamily
                            )
                        } else {
                            Text("Defaults to Cost Basis; update anytime to track market gains or losses")
                        }
                    },
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invest_fair_value_input")
                )
            }

            // Dual Accounting Mode Toggle (only when creating a new ASSET_BUY and Investments category exists)
            if (editingEntry == null && entryType == InvestmentEntryType.ASSET_BUY && hasInvestmentsCategory) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Also log as Investments Expense?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (recordAsExpense) {
                                    "Budgeted under Investments % category AND capitalized into Asset Account (zero double-count)"
                                } else {
                                    "Pure Asset Account (IAS 7 Investing Outflow — excluded from living expenses)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = recordAsExpense,
                            onCheckedChange = { recordAsExpense = it },
                            modifier = Modifier.testTag("invest_record_as_expense_switch")
                        )
                    }
                }
            }

            // Date selector
            if (!isExpenseLinked) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Date: ${FinanceAnalytics.formatShortDate(dateMillis)}")
                }
            }

            // Note
            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 240) noteText = it },
                label = { Text("Note / Broker / Units (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val cost = parsedCostCents ?: return@Button
                    val fair = parsedFairValueCents ?: cost
                    val finalFair = when (entryType) {
                        InvestmentEntryType.DIVIDEND_GAIN, InvestmentEntryType.ASSET_SELL -> cost
                        else -> fair
                    }
                    onSave(
                        editingEntry?.id,
                        titleText.trim(),
                        assetClass,
                        entryType,
                        cost,
                        finalFair,
                        dateMillis,
                        noteText.trim().takeIf { it.isNotEmpty() },
                        recordAsExpense
                    )
                    onDismiss()
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (entryType == InvestmentEntryType.ASSET_SELL) CoralDanger else IndigoAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_investment_button")
            ) {
                Text(
                    text = when {
                        editingEntry != null -> "Update Investment"
                        entryType == InvestmentEntryType.DIVIDEND_GAIN -> "Record Dividend / Yield"
                        entryType == InvestmentEntryType.ASSET_SELL -> "Confirm Asset Disposal"
                        recordAsExpense -> "Log Expense & Capitalize Asset"
                        else -> "Add Investment Asset"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
