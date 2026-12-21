package com.example.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CategorySuggestion
import com.example.data.model.BudgetCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.IncomeEntry
import com.example.data.model.IncomeFrequency
import com.example.domain.BudgetHealthStatus
import com.example.domain.CategoryBudgetSummary
import com.example.domain.DailyDigestReport
import com.example.domain.FinanceAnalytics
import com.example.domain.PurchaseVerdict
import com.example.domain.SavingsIntelligence
import com.example.ui.components.AnimatedBudgetProgressBar
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.CategoryIcons
import com.example.ui.theme.CategoryPalette
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestMid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintGlow
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private fun parseAmountToCents(raw: String): Long? {
    val clean = raw.replace(",", "").trim()
    val value = clean.toDoubleOrNull() ?: return null
    if (value <= 0.0 || value > 1_000_000_000.0) return null
    return (value * 100.0).roundToLong().takeIf { it > 0L }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditExpenseSheet(
    editingExpense: ExpenseEntry?,
    presetCategoryId: String?,
    initialAmountCents: Long? = null,
    initialTitle: String? = null,
    categories: List<BudgetCategory>,
    categorySummaries: List<CategoryBudgetSummary>,
    savingsIntelligence: SavingsIntelligence,
    monthlyIncomeCents: Long,
    alertThresholdPercent: Long,
    currencySymbol: String,
    autoSaveEnabled: Boolean = true,
    autoSavePercent: Long = 10L,
    onOpenOcrScan: (() -> Unit)? = null,
    suggestCategory: (String) -> CategorySuggestion?,
    onSave: (
        id: String?,
        title: String,
        amountCents: Long,
        category: BudgetCategory,
        dateEpochMillis: Long,
        note: String?,
        autoCategorized: Boolean
    ) -> Unit,
    onDelete: ((String) -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember {
        mutableStateOf(
            when {
                editingExpense != null -> String.format(Locale.US, "%.2f", editingExpense.amountCents / 100.0)
                initialAmountCents != null && initialAmountCents > 0L ->
                    String.format(Locale.US, "%.2f", initialAmountCents / 100.0)
                else -> ""
            }
        )
    }
    var titleText by remember { mutableStateOf(editingExpense?.title ?: initialTitle ?: "") }
    var noteText by remember { mutableStateOf(editingExpense?.note ?: "") }
    var dateMillis by remember {
        mutableLongStateOf(editingExpense?.dateEpochMillis ?: System.currentTimeMillis())
    }
    var selectedCategoryId by remember {
        mutableStateOf(
            editingExpense?.categoryId
                ?: presetCategoryId?.let { preset ->
                    categories.firstOrNull { it.id == preset }?.id
                        ?: when (preset) {
                            "cat_food" -> categories.firstOrNull { it.name.contains("food", ignoreCase = true) }?.id
                            "cat_transport" -> categories.firstOrNull { it.name.contains("transport", ignoreCase = true) }?.id
                            "cat_shopping" -> categories.firstOrNull { it.name.contains("shop", ignoreCase = true) }?.id
                            else -> null
                        }
                }
                ?: categories.firstOrNull()?.id
                ?: ""
        )
    }
    var userManuallyPickedCategory by remember { mutableStateOf(editingExpense != null || presetCategoryId != null) }
    var activeSuggestion by remember { mutableStateOf<CategorySuggestion?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Live smart categorization as user types description
    LaunchedEffect(titleText) {
        val suggestion = suggestCategory(titleText)
        activeSuggestion = suggestion
        if (suggestion != null && !userManuallyPickedCategory) {
            selectedCategoryId = suggestion.category.id
        }
    }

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

    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
    val parsedCents = parseAmountToCents(amountText)
    val canSave = parsedCents != null && titleText.trim().isNotEmpty() && selectedCategory != null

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
                    text = if (editingExpense == null) "Log Daily Expense" else "Edit Expense",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (editingExpense != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(editingExpense.id)
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("delete_expense_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                } else if (editingExpense == null && onOpenOcrScan != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenOcrScan()
                        },
                        modifier = Modifier.testTag("expense_sheet_scan_btn")
                    ) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan Bill")
                    }
                }
            }

            // Amount Input + Quick Pills
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = input
                },
                label = { Text("Amount ($currencySymbol)") },
                prefix = { Text(currencySymbol, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold) },
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                listOf("5", "12", "25", "50", "100").forEach { quick ->
                    FilterChip(
                        selected = amountText == quick,
                        onClick = { amountText = quick },
                        label = { Text("$currencySymbol$quick", fontFamily = JetBrainsMonoFamily) }
                    )
                }
            }

            // Description / Merchant Input
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text("Merchant or Description") },
                placeholder = { Text("e.g., Starbucks Latte, Uber, Whole Foods") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_title_input")
            )

            // Animated Smart Categorization Suggestion Banner
            AnimatedVisibility(
                visible = activeSuggestion != null,
                enter = fadeIn() + slideInVertically { -it / 3 }
            ) {
                activeSuggestion?.let { suggestion ->
                    Surface(
                        onClick = {
                            selectedCategoryId = suggestion.category.id
                            userManuallyPickedCategory = false
                        },
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_suggestion_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${suggestion.reason} → ${suggestion.category.name}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Category Horizontal Selector
            Text(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(categories, key = { it.id }) { cat ->
                    val isSelected = cat.id == selectedCategoryId
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedCategoryId = cat.id
                            userManuallyPickedCategory = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = CategoryIcons.iconFor(cat.iconKey),
                                contentDescription = null,
                                tint = Color(cat.colorHex),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(cat.name) },
                        modifier = Modifier.testTag("expense_cat_chip_${cat.id}")
                    )
                }
            }

            // Date & Note Row
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Date: ${FinanceAnalytics.formatShortDate(dateMillis)}")
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 240) noteText = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Real-time Budget & Savings Impact Preview before logging
            val liveEvaluation = remember(parsedCents, selectedCategory, categorySummaries, savingsIntelligence) {
                if (parsedCents != null && selectedCategory != null && monthlyIncomeCents > 0L) {
                    FinanceAnalytics.evaluatePurchase(
                        amountCents = parsedCents,
                        category = selectedCategory,
                        summaries = categorySummaries,
                        savingsIntel = savingsIntelligence,
                        monthlyIncomeCents = monthlyIncomeCents,
                        alertThresholdPercent = alertThresholdPercent,
                        currencySymbol = currencySymbol,
                        editingExpenseId = editingExpense?.id,
                        existingExpenseAmountCents = editingExpense?.amountCents ?: 0L,
                        existingExpenseCategoryId = editingExpense?.categoryId
                    )
                } else null
            }

            AnimatedVisibility(
                visible = liveEvaluation != null,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                liveEvaluation?.let { eval ->
                    val container = when (eval.verdict) {
                        PurchaseVerdict.SMART_BUY -> MaterialTheme.colorScheme.primaryContainer
                        PurchaseVerdict.CAUTION -> MaterialTheme.colorScheme.secondaryContainer
                        PurchaseVerdict.RECONSIDER -> MaterialTheme.colorScheme.errorContainer
                    }
                    val content = when (eval.verdict) {
                        PurchaseVerdict.SMART_BUY -> MaterialTheme.colorScheme.onPrimaryContainer
                        PurchaseVerdict.CAUTION -> MaterialTheme.colorScheme.onSecondaryContainer
                        PurchaseVerdict.RECONSIDER -> MaterialTheme.colorScheme.onErrorContainer
                    }
                    Surface(
                        color = container,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_live_impact_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (eval.verdict == PurchaseVerdict.SMART_BUY) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.WarningAmber
                                },
                                contentDescription = null,
                                tint = content,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = eval.headline,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = content
                                )
                                Text(
                                    text = if (eval.categoryLimitCents > 0L) {
                                        "${eval.categoryName}: ${eval.categoryUsageBeforePercent.roundToInt()}% → ${eval.categoryUsageAfterPercent.roundToInt()}% • Month-end savings ${FinanceAnalytics.formatCompactCurrency(eval.projectedSavingsAfterCents, currencySymbol)}"
                                    } else {
                                        eval.explanation
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = content.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }

            // Live IFRS Investment Capitalization or Auto-Save Preview Banner
            val isInvestmentSelected = selectedCategory != null && FinanceAnalytics.isInvestmentCategory(selectedCategory)
            val autoSaveCents = remember(parsedCents, selectedCategory, autoSaveEnabled, autoSavePercent) {
                if (parsedCents != null && selectedCategory != null) {
                    FinanceAnalytics.computeAutoSaveCents(
                        amountCents = parsedCents,
                        autoSaveEnabled = autoSaveEnabled,
                        autoSavePercent = autoSavePercent,
                        isSavingsCategory = FinanceAnalytics.isSavingsCategory(selectedCategory)
                    )
                } else 0L
            }

            AnimatedVisibility(
                visible = isInvestmentSelected && parsedCents != null,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                parsedCents?.let { invCents ->
                    Surface(
                        color = Color(0xFF4F46E5).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_ifrs_invest_preview")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = Color(0xFF4F46E5),
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "IFRS Rule: +${FinanceAnalytics.formatCurrency(invCents, currencySymbol)} → Investment Assets",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Counted in Investments budget & capitalized into Net Worth Assets • 10% auto-save skipped",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !isInvestmentSelected && autoSaveCents > 0L && parsedCents != null,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                parsedCents?.let { expCents ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_auto_save_preview")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Save (${autoSavePercent}%): +${FinanceAnalytics.formatCurrency(autoSaveCents, currencySymbol)} → Savings Account",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${FinanceAnalytics.formatCurrency(expCents + autoSaveCents, currencySymbol)} reserved from Monthly Safe Balance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val cents = parsedCents ?: return@Button
                    val cat = selectedCategory ?: return@Button
                    val wasAuto = activeSuggestion?.category?.id == cat.id && !userManuallyPickedCategory
                    onSave(
                        editingExpense?.id,
                        titleText.trim(),
                        cents,
                        cat,
                        dateMillis,
                        noteText.trim().takeIf { it.isNotEmpty() },
                        wasAuto
                    )
                    onDismiss()
                },
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_expense_button")
            ) {
                Text(
                    text = if (editingExpense == null) "Save Expense" else "Update Expense",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditIncomeSheet(
    editingIncome: IncomeEntry?,
    currencySymbol: String,
    onOpenOcrScan: (() -> Unit)? = null,
    onSave: (
        id: String?,
        title: String,
        amountCents: Long,
        recurring: Boolean,
        frequency: IncomeFrequency,
        active: Boolean,
        dateEpochMillis: Long,
        note: String?
    ) -> Unit,
    onDelete: ((String) -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleText by remember { mutableStateOf(editingIncome?.title ?: "") }
    var amountText by remember {
        mutableStateOf(
            if (editingIncome != null) String.format(Locale.US, "%.2f", editingIncome.amountCents / 100.0)
            else ""
        )
    }
    var recurring by remember { mutableStateOf(editingIncome?.recurring ?: true) }
    var frequency by remember {
        mutableStateOf(
            editingIncome?.frequencyEnum()?.takeIf { it != IncomeFrequency.ONCE } ?: IncomeFrequency.MONTHLY
        )
    }
    var dateMillis by remember { mutableLongStateOf(editingIncome?.dateEpochMillis ?: System.currentTimeMillis()) }
    var noteText by remember { mutableStateOf(editingIncome?.note ?: "") }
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
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dpState) }
    }

    val parsedCents = parseAmountToCents(amountText)
    val canSave = parsedCents != null && titleText.trim().isNotEmpty()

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
                    text = if (editingIncome == null) "Add Income" else "Edit Income",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (editingIncome != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(editingIncome.id)
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete")
                    }
                } else if (editingIncome == null && onOpenOcrScan != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenOcrScan()
                        },
                        modifier = Modifier.testTag("income_sheet_scan_btn")
                    ) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan Slip")
                    }
                }
            }

            OutlinedTextField(
                value = titleText,
                onValueChange = { if (it.length <= 100) titleText = it },
                label = { Text("Income Source") },
                placeholder = { Text("e.g., Monthly Salary, Freelance, Bonus") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("income_title_input")
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = input
                },
                label = { Text("Amount ($currencySymbol)") },
                prefix = { Text(currencySymbol, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold) },
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("income_amount_input")
            )

            // Recurring Salary Toggle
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text("Recurring Income (e.g. Salary)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Automatically counts toward your monthly % budget",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = recurring,
                        onCheckedChange = { recurring = it },
                        modifier = Modifier.testTag("income_recurring_switch")
                    )
                }
            }

            AnimatedVisibility(visible = recurring) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pay Frequency",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(
                            IncomeFrequency.WEEKLY,
                            IncomeFrequency.BIWEEKLY,
                            IncomeFrequency.MONTHLY,
                            IncomeFrequency.YEARLY
                        ).forEach { freq ->
                            FilterChip(
                                selected = frequency == freq,
                                onClick = { frequency = freq },
                                label = { Text(freq.label) },
                                modifier = Modifier.testTag("freq_chip_${freq.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (recurring) "Start Date: ${FinanceAnalytics.formatShortDate(dateMillis)}"
                    else "Received Date: ${FinanceAnalytics.formatShortDate(dateMillis)}"
                )
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 240) noteText = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val cents = parsedCents ?: return@Button
                    onSave(
                        editingIncome?.id,
                        titleText.trim(),
                        cents,
                        recurring,
                        if (recurring) frequency else IncomeFrequency.ONCE,
                        editingIncome?.active ?: true,
                        dateMillis,
                        noteText.trim().takeIf { it.isNotEmpty() }
                    )
                    onDismiss()
                },
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_income_button")
            ) {
                Text(
                    text = if (editingIncome == null) "Save Income" else "Update Income",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCategorySheet(
    editingCategory: BudgetCategory?,
    onSave: (id: String?, name: String, iconKey: String, colorHex: Long, allocationPercent: Long) -> Unit,
    onDelete: ((String) -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(editingCategory?.name ?: "") }
    var iconKey by remember { mutableStateOf(editingCategory?.iconKey ?: "category") }
    var colorHex by remember { mutableLongStateOf(editingCategory?.colorHex ?: CategoryPalette.first()) }
    var allocSlider by remember { mutableFloatStateOf((editingCategory?.allocationPercent ?: 10L).toFloat()) }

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
                    text = if (editingCategory == null) "New Budget Category" else "Edit Category",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (editingCategory != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(editingCategory.id)
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Delete") }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                label = { Text("Category Name") },
                placeholder = { Text("e.g., Groceries, Fitness, Travel") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Planned Income Share", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${allocSlider.roundToLong()}%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(colorHex)
                )
            }
            Slider(
                value = allocSlider,
                onValueChange = { allocSlider = it },
                valueRange = 0f..60f
            )

            Text("Icon", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CategoryIcons.allOptions) { opt ->
                    val selected = opt.key == iconKey
                    Surface(
                        onClick = { iconKey = opt.key },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) Color(colorHex).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selected) BorderStroke(1.5.dp, Color(colorHex)) else null,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = opt.icon,
                                contentDescription = opt.label,
                                tint = if (selected) Color(colorHex) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Text("Accent Color", style = MaterialTheme.typography.titleSmall)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                CategoryPalette.forEach { hex ->
                    val selected = hex == colorHex
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { colorHex = hex }
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .then(
                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                    )
                }
            }

            Button(
                onClick = {
                    onSave(editingCategory?.id, name.trim(), iconKey, colorHex, allocSlider.roundToLong())
                    onDismiss()
                },
                enabled = name.trim().isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_category_button")
            ) {
                Text(if (editingCategory == null) "Create Category" else "Save Changes")
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSmartRuleSheet(
    categories: List<BudgetCategory>,
    onSave: (keyword: String, category: BudgetCategory) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keyword by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id ?: "") }
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Create Smart Budgeting Rule",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "When an expense description contains this keyword, FinPulse automatically assigns the selected category.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = keyword,
                onValueChange = { if (it.length <= 80) keyword = it },
                label = { Text("Keyword or Merchant") },
                placeholder = { Text("e.g., starbucks, uber, trader joe") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_keyword_input")
            )

            Text("Assign to Category", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = cat.id == selectedCategoryId,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) }
                    )
                }
            }

            Button(
                onClick = {
                    val cat = selectedCategory ?: return@Button
                    onSave(keyword.trim(), cat)
                    onDismiss()
                },
                enabled = keyword.trim().length >= 2 && selectedCategory != null,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_rule_button")
            ) {
                Text("Save Smart Rule")
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyDigestReportSheet(
    digest: DailyDigestReport,
    currencySymbol: String,
    reportTimeLabel: String,
    categories: List<BudgetCategory>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val catById = categories.associateBy { it.id }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Nightly Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(ForestDeep, ForestMid)))
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = MintGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "DAILY REPORT • $reportTimeLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintGlow
                        )
                    }
                    Text(
                        text = digest.dateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFC0DDD5)
                    )
                    Text(
                        text = FinanceAnalytics.formatCurrency(digest.todaySpentCents, currencySymbol),
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = Color.White
                    )
                    val targetRatio = if (digest.dailyTargetCents > 0L) {
                        digest.todaySpentCents.toFloat() / digest.dailyTargetCents.toFloat()
                    } else 0f
                    AnimatedBudgetProgressBar(
                        usageRatio = targetRatio,
                        status = when {
                            digest.dailyTargetCents > 0L && digest.todaySpentCents > digest.dailyTargetCents -> BudgetHealthStatus.EXCEEDED
                            digest.dailyTargetCents > 0L && targetRatio >= 0.8f -> BudgetHealthStatus.NEAR_LIMIT
                            else -> BudgetHealthStatus.HEALTHY
                        },
                        trackColor = Color.White.copy(alpha = 0.16f),
                        height = 7.dp
                    )
                    Text(
                        text = if (digest.dailyTargetCents > 0L) {
                            if (digest.remainingDailyCents >= 0L) {
                                "Under your ${FinanceAnalytics.formatCurrency(digest.dailyTargetCents, currencySymbol)} daily target by ${FinanceAnalytics.formatCurrency(digest.remainingDailyCents, currencySymbol)}"
                            } else {
                                "Over today's ${FinanceAnalytics.formatCurrency(digest.dailyTargetCents, currencySymbol)} target by ${FinanceAnalytics.formatCurrency(-digest.remainingDailyCents, currencySymbol)}"
                            }
                        } else {
                            "${digest.todayExpenses.size} expense${if (digest.todayExpenses.size == 1) "" else "s"} logged today"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5EDE6)
                    )
                }
            }

            // Key Highlights Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Transactions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${digest.todayExpenses.size}",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily)
                        )
                    }
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Top Category", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = digest.topCategoryName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Budget Health Status
            val hasWarnings = digest.exceededCategories.isNotEmpty() || digest.nearLimitCategories.isNotEmpty()
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (hasWarnings) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (hasWarnings) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (hasWarnings) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = when {
                            digest.exceededCategories.isNotEmpty() ->
                                "${digest.exceededCategories.joinToString { it.category.name }} exceeded monthly budget."
                            digest.nearLimitCategories.isNotEmpty() ->
                                "${digest.nearLimitCategories.joinToString { it.category.name }} nearing monthly budget limit."
                            else ->
                                "Great discipline! All budget categories are healthy tonight."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hasWarnings) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Today's Expenses List
            if (digest.todayExpenses.isNotEmpty()) {
                Text("Today's Breakdown", style = MaterialTheme.typography.titleMedium)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    digest.todayExpenses.forEach { exp ->
                        val cat = catById[exp.categoryId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CategoryAvatar(
                                iconKey = cat?.iconKey ?: "category",
                                colorHex = cat?.colorHex ?: 0xFF0B6E4FL,
                                size = 34.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleSmall)
                                Text(exp.categoryName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = FinanceAnalytics.formatCurrency(exp.amountCents, currencySymbol),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("close_daily_report_btn")
            ) {
                Text("Done for Tonight")
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
