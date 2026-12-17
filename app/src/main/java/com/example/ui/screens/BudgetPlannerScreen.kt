package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BudgetCategory
import com.example.data.model.IncomeEntry
import com.example.data.model.SmartRule
import com.example.domain.BudgetHealthStatus
import com.example.domain.CategoryBudgetSummary
import com.example.domain.FinanceAnalytics
import com.example.ui.FinanceDashboardState
import com.example.ui.components.AnimatedBudgetProgressBar
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.components.CategoryAvatar
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class BudgetSubTab(val label: String) {
    ALLOCATIONS("Budget %"),
    INCOME("Income"),
    RULES("Smart Rules")
}

@Composable
fun BudgetPlannerScreen(
    state: FinanceDashboardState,
    onAddIncome: () -> Unit,
    onEditIncome: (IncomeEntry) -> Unit,
    onToggleIncomeActive: (IncomeEntry, Boolean) -> Unit,
    onDeleteIncome: (String) -> Unit,
    onAddCategory: () -> Unit,
    onEditCategory: (BudgetCategory) -> Unit,
    onUpdateCategoryAllocation: (String, Long) -> Unit,
    onAutoBalance100: () -> Unit,
    onAddSmartRule: () -> Unit,
    onToggleSmartRule: (SmartRule, Boolean) -> Unit,
    onDeleteSmartRule: (String) -> Unit
) {
    var activeSubTab by rememberSaveable { mutableStateOf(BudgetSubTab.ALLOCATIONS) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Income & Budget Plan",
                style = MaterialTheme.typography.headlineLarge
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_subtab_selector")
            ) {
                BudgetSubTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = activeSubTab == tab,
                        onClick = { activeSubTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = BudgetSubTab.entries.size
                        ),
                        modifier = Modifier.testTag("budget_tab_${tab.name.lowercase()}")
                    ) {
                        Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        AnimatedContent(
            targetState = activeSubTab,
            label = "budget_subtab_anim",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                BudgetSubTab.ALLOCATIONS -> AllocationsSection(
                    state = state,
                    onAddCategory = onAddCategory,
                    onEditCategory = onEditCategory,
                    onUpdateAllocation = onUpdateCategoryAllocation,
                    onAutoBalance100 = onAutoBalance100
                )

                BudgetSubTab.INCOME -> IncomeSection(
                    state = state,
                    onAddIncome = onAddIncome,
                    onEditIncome = onEditIncome,
                    onToggleIncomeActive = onToggleIncomeActive,
                    onDeleteIncome = onDeleteIncome
                )

                BudgetSubTab.RULES -> SmartRulesSection(
                    state = state,
                    onAddSmartRule = onAddSmartRule,
                    onToggleSmartRule = onToggleSmartRule,
                    onDeleteSmartRule = onDeleteSmartRule
                )
            }
        }
    }
}

@Composable
private fun AllocationsSection(
    state: FinanceDashboardState,
    onAddCategory: () -> Unit,
    onEditCategory: (BudgetCategory) -> Unit,
    onUpdateAllocation: (String, Long) -> Unit,
    onAutoBalance100: () -> Unit
) {
    val totalPct = state.totalAllocatedPercent
    val symbol = state.currencySymbol

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Allocation Overview Card with Stacked Color Bar
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Allocated Income",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "$totalPct%",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    color = when {
                                        totalPct > 100L -> CoralDanger
                                        totalPct == 100L -> MaterialTheme.colorScheme.primary
                                        else -> GoldAccent
                                    }
                                )
                                Text(
                                    text = "of ${FinanceAnalytics.formatCurrency(state.monthlyPlannedIncomeCents, symbol)}/mo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }

                        if (totalPct != 100L && state.categories.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = onAutoBalance100,
                                modifier = Modifier.testTag("auto_balance_100_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Balance,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Fit 100%")
                            }
                        }
                    }

                    // Multi-segment stacked allocation bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val denominator = totalPct.coerceAtLeast(100L).toFloat()
                        state.categories.filter { it.allocationPercent > 0L }.forEach { cat ->
                            val weight = (cat.allocationPercent / denominator).coerceAtLeast(0.01f)
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(weight)
                                    .background(Color(cat.colorHex))
                            )
                        }
                        if (totalPct < 100L) {
                            Spacer(modifier = Modifier.weight(((100L - totalPct) / 100f).coerceAtLeast(0.01f)))
                        }
                    }

                    Text(
                        text = when {
                            totalPct == 100L -> "Perfect! 100% of your monthly income is planned across categories."
                            totalPct < 100L -> "${100L - totalPct}% unallocated buffer remaining."
                            else -> "Over-allocated by ${totalPct - 100L}%. Adjust sliders or tap Fit 100%."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (totalPct > 100L) CoralDanger else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Section Header + Add Category CTA
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Categories (${state.categorySummaries.size})",
                    style = MaterialTheme.typography.titleLarge
                )
                FilledTonalButton(
                    onClick = onAddCategory,
                    modifier = Modifier.testTag("add_category_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Category")
                }
            }
        }

        items(state.categorySummaries, key = { it.category.id }) { summary ->
            CategoryAllocationCard(
                summary = summary,
                monthlyIncomeCents = state.monthlyPlannedIncomeCents,
                currencySymbol = symbol,
                onEdit = { onEditCategory(summary.category) },
                onCommitAllocation = { pct -> onUpdateAllocation(summary.category.id, pct) }
            )
        }
    }
}

@Composable
private fun CategoryAllocationCard(
    summary: CategoryBudgetSummary,
    monthlyIncomeCents: Long,
    currencySymbol: String,
    onEdit: () -> Unit,
    onCommitAllocation: (Long) -> Unit
) {
    var sliderVal by remember(summary.category.id, summary.category.allocationPercent) {
        mutableFloatStateOf(summary.category.allocationPercent.toFloat())
    }
    val livePct = sliderVal.roundToLong()
    val liveLimitCents = ((monthlyIncomeCents * livePct) / 100.0).toLong()
    val liveRatio = if (liveLimitCents > 0L) summary.spentCents.toFloat() / liveLimitCents.toFloat() else 0f

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    CategoryAvatar(
                        iconKey = summary.category.iconKey,
                        colorHex = summary.category.colorHex,
                        size = 42.dp
                    )
                    Column {
                        Text(
                            text = summary.category.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Spent ${FinanceAnalytics.formatCurrency(summary.spentCents, currencySymbol)} of ${FinanceAnalytics.formatCurrency(liveLimitCents, currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = Color(summary.category.colorHex).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "$livePct%",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(summary.category.colorHex),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_category_${summary.category.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${summary.category.name}",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Slider(
                value = sliderVal,
                onValueChange = { sliderVal = it },
                onValueChangeFinished = {
                    if (livePct != summary.category.allocationPercent) {
                        onCommitAllocation(livePct)
                    }
                },
                valueRange = 0f..60f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(summary.category.colorHex),
                    activeTrackColor = Color(summary.category.colorHex)
                ),
                modifier = Modifier.testTag("slider_category_${summary.category.id}")
            )

            AnimatedBudgetProgressBar(
                usageRatio = liveRatio,
                status = summary.status,
                height = 6.dp
            )
        }
    }
}

@Composable
private fun IncomeSection(
    state: FinanceDashboardState,
    onAddIncome: () -> Unit,
    onEditIncome: (IncomeEntry) -> Unit,
    onToggleIncomeActive: (IncomeEntry, Boolean) -> Unit,
    onDeleteIncome: (String) -> Unit
) {
    val symbol = state.currencySymbol
    val recurringIncomes = state.incomes.filter { it.recurring }
    val manualIncomes = state.incomes.filter { !it.recurring }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Monthly Planned Income",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AnimatedCurrencyText(
                            amountCents = state.monthlyPlannedIncomeCents,
                            currencySymbol = symbol,
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${recurringIncomes.count { it.active }} active recurring • ${manualIncomes.size} manual entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Button(
                        onClick = onAddIncome,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_income_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Income")
                    }
                }
            }
        }

        if (state.incomes.isEmpty()) {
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
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "Add your salary or income",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Mark salaries as recurring (monthly, bi-weekly, weekly) or add one-time income manually.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            if (recurringIncomes.isNotEmpty()) {
                item {
                    Text(
                        text = "Recurring Streams",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(recurringIncomes, key = { it.id }) { income ->
                    IncomeEntryCard(
                        income = income,
                        currencySymbol = symbol,
                        onEdit = { onEditIncome(income) },
                        onToggleActive = { onToggleIncomeActive(income, it) },
                        onDelete = { onDeleteIncome(income.id) }
                    )
                }
            }

            if (manualIncomes.isNotEmpty()) {
                item {
                    Text(
                        text = "Manual One-Time Entries",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(manualIncomes, key = { it.id }) { income ->
                    IncomeEntryCard(
                        income = income,
                        currencySymbol = symbol,
                        onEdit = { onEditIncome(income) },
                        onToggleActive = { onToggleIncomeActive(income, it) },
                        onDelete = { onDeleteIncome(income.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun IncomeEntryCard(
    income: IncomeEntry,
    currencySymbol: String,
    onEdit: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("income_card_${income.id}")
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
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (income.recurring) EmeraldBright.copy(alpha = 0.14f)
                        else GoldAccent.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (income.recurring) Icons.Rounded.Repeat else Icons.Rounded.TrendingUp,
                    contentDescription = null,
                    tint = if (income.recurring) EmeraldBright else GoldAccent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = income.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (income.recurring) {
                        "${income.frequencyEnum().label} • ~${FinanceAnalytics.formatCompactCurrency(income.monthlyNormalizedCents(), currencySymbol)}/mo"
                    } else {
                        "One-time • ${FinanceAnalytics.formatShortDate(income.dateEpochMillis)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FinanceAnalytics.formatCurrency(income.amountCents, currencySymbol, includeSign = true),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (income.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (income.recurring) {
                        Switch(
                            checked = income.active,
                            onCheckedChange = onToggleActive,
                            modifier = Modifier.testTag("toggle_income_${income.id}")
                        )
                    } else {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_income_${income.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete income",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartRulesSection(
    state: FinanceDashboardState,
    onAddSmartRule: () -> Unit,
    onToggleSmartRule: (SmartRule, Boolean) -> Unit,
    onDeleteSmartRule: (String) -> Unit
) {
    val catById = state.categories.associateBy { it.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Adaptive Smart Rules",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Every time you categorize an expense, FinPulse learns the merchant so future expenses auto-categorize instantly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Button(
                        onClick = onAddSmartRule,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_smart_rule_btn")
                    ) {
                        Text("New")
                    }
                }
            }
        }

        if (state.smartRules.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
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
                        Text(
                            text = "No rules learned yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Log a few daily expenses or create a custom keyword rule (e.g. \"coffee\" -> Food & Dining).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.smartRules, key = { it.id }) { rule ->
                val cat = catById[rule.categoryId]
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryAvatar(
                            iconKey = cat?.iconKey ?: "category",
                            colorHex = cat?.colorHex ?: 0xFF0B6E4FL,
                            size = 40.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "\"${rule.keyword}\" → ${rule.categoryName}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (rule.autoLearned) {
                                    "Auto-learned • matched ${rule.matchCount}x"
                                } else {
                                    "Custom rule • priority match"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { onToggleSmartRule(rule, it) },
                            modifier = Modifier.testTag("toggle_rule_${rule.id}")
                        )
                        IconButton(
                            onClick = { onDeleteSmartRule(rule.id) },
                            modifier = Modifier.testTag("delete_rule_${rule.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete rule",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
