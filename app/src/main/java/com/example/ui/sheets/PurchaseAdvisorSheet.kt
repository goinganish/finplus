package com.example.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CategorySuggestion
import com.example.data.model.BudgetCategory
import com.example.domain.BudgetHealthStatus
import com.example.domain.CategoryBudgetSummary
import com.example.domain.FinanceAnalytics
import com.example.domain.PurchaseVerdict
import com.example.domain.SavingsIntelligence
import com.example.ui.components.AnimatedBudgetProgressBar
import com.example.ui.components.CategoryIcons
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private fun parseAdvisorAmountCents(raw: String): Long? {
    val clean = raw.replace(",", "").trim()
    val value = clean.toDoubleOrNull() ?: return null
    if (value <= 0.0 || value > 1_000_000_000.0) return null
    return (value * 100.0).roundToLong().takeIf { it > 0L }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseAdvisorSheet(
    categories: List<BudgetCategory>,
    categorySummaries: List<CategoryBudgetSummary>,
    savingsIntelligence: SavingsIntelligence,
    monthlyIncomeCents: Long,
    alertThresholdPercent: Long,
    currencySymbol: String,
    suggestCategory: (String) -> CategorySuggestion?,
    onSkipAndSave: (amountCents: Long, itemTitle: String) -> Unit,
    onProceedToLogExpense: (amountCents: Long, itemTitle: String, categoryId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember { mutableStateOf("") }
    var itemTitle by remember { mutableStateOf("") }
    var selectedCategoryId by remember {
        mutableStateOf(
            categories.firstOrNull { !it.name.contains("saving", ignoreCase = true) }?.id
                ?: categories.firstOrNull()?.id
                ?: ""
        )
    }
    var userPickedCategory by remember { mutableStateOf(false) }

    LaunchedEffect(itemTitle) {
        if (itemTitle.trim().length >= 2 && !userPickedCategory) {
            suggestCategory(itemTitle)?.let { suggestion ->
                selectedCategoryId = suggestion.category.id
            }
        }
    }

    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
    val parsedCents = parseAdvisorAmountCents(amountText)
    val evaluation = remember(parsedCents, selectedCategory, categorySummaries, savingsIntelligence) {
        if (parsedCents != null && selectedCategory != null) {
            FinanceAnalytics.evaluatePurchase(
                amountCents = parsedCents,
                category = selectedCategory,
                summaries = categorySummaries,
                savingsIntel = savingsIntelligence,
                monthlyIncomeCents = monthlyIncomeCents,
                alertThresholdPercent = alertThresholdPercent,
                currencySymbol = currencySymbol
            )
        } else null
    }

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Savings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "Can I Afford This?",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Check how a purchase affects your budget & savings before buying.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = input
                },
                label = { Text("Purchase Price ($currencySymbol)") },
                prefix = {
                    Text(
                        currencySymbol,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    )
                },
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("advisor_amount_input")
            )

            OutlinedTextField(
                value = itemTitle,
                onValueChange = { if (it.length <= 100) itemTitle = it },
                label = { Text("What are you thinking of buying? (optional)") },
                placeholder = { Text("e.g., New headphones, Dinner out, Sneakers") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("advisor_title_input")
            )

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
                    FilterChip(
                        selected = cat.id == selectedCategoryId,
                        onClick = {
                            selectedCategoryId = cat.id
                            userPickedCategory = true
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
                        modifier = Modifier.testTag("advisor_cat_${cat.id}")
                    )
                }
            }

            // Live Intelligent Purchase Verdict
            AnimatedVisibility(
                visible = evaluation != null,
                enter = fadeIn() + expandVertically()
            ) {
                evaluation?.let { eval ->
                    val (bgColor, fgColor, accentColor, icon) = when (eval.verdict) {
                        PurchaseVerdict.SMART_BUY -> Quad(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                            EmeraldBright,
                            Icons.Rounded.CheckCircle
                        )
                        PurchaseVerdict.CAUTION -> Quad(
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer,
                            GoldAccent,
                            Icons.Rounded.Info
                        )
                        PurchaseVerdict.RECONSIDER -> Quad(
                            MaterialTheme.colorScheme.errorContainer,
                            MaterialTheme.colorScheme.onErrorContainer,
                            CoralDanger,
                            Icons.Rounded.WarningAmber
                        )
                    }

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = bgColor),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("advisor_verdict_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = fgColor,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = eval.headline,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = fgColor
                                    )
                                    Text(
                                        text = eval.explanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fgColor.copy(alpha = 0.9f)
                                    )
                                }
                            }

                            if (eval.categoryLimitCents > 0L) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${eval.categoryName} Budget Impact",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fgColor.copy(alpha = 0.85f)
                                        )
                                        Text(
                                            text = "${eval.categoryUsageBeforePercent.roundToInt()}% → ${eval.categoryUsageAfterPercent.roundToInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = fgColor
                                        )
                                    }
                                    AnimatedBudgetProgressBar(
                                        usageRatio = eval.categoryUsageAfterPercent / 100f,
                                        status = when (eval.verdict) {
                                            PurchaseVerdict.SMART_BUY -> BudgetHealthStatus.HEALTHY
                                            PurchaseVerdict.CAUTION -> BudgetHealthStatus.NEAR_LIMIT
                                            PurchaseVerdict.RECONSIDER -> BudgetHealthStatus.EXCEEDED
                                        },
                                        trackColor = fgColor.copy(alpha = 0.16f),
                                        height = 7.dp
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Daily Pace Cost",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", eval.daysOfSafeSpendConsumed)} days",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Month-End Savings",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = FinanceAnalytics.formatCompactCurrency(
                                                eval.projectedSavingsAfterCents,
                                                currencySymbol
                                            ),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (eval.projectedSavingsAfterCents < savingsIntelligence.plannedSavingsTargetCents) {
                                                CoralDanger
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (parsedCents != null && selectedCategory != null) {
                val emphasizeSkip = evaluation?.verdict != PurchaseVerdict.SMART_BUY

                if (emphasizeSkip) {
                    Button(
                        onClick = {
                            onSkipAndSave(parsedCents, itemTitle.trim().ifBlank { selectedCategory.name })
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("advisor_skip_save_button")
                    ) {
                        Icon(Icons.Rounded.Savings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Skip & Save ${FinanceAnalytics.formatCurrency(parsedCents, currencySymbol)}")
                    }
                    FilledTonalButton(
                        onClick = {
                            onProceedToLogExpense(parsedCents, itemTitle.trim(), selectedCategory.id)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("advisor_proceed_log_button")
                    ) {
                        Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Log Expense Anyway")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onSkipAndSave(parsedCents, itemTitle.trim().ifBlank { selectedCategory.name })
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("advisor_skip_save_button")
                        ) {
                            Text("Skip & Save")
                        }
                        Button(
                            onClick = {
                                onProceedToLogExpense(parsedCents, itemTitle.trim(), selectedCategory.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("advisor_proceed_log_button")
                        ) {
                            Text("Log Expense")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
