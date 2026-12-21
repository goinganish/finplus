package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.animation.Crossfade
import androidx.compose.material.icons.rounded.TrendingUp
import com.example.data.model.InvestmentAssetClass
import com.example.data.model.InvestmentEntryType
import com.example.data.model.SavingsEntry
import com.example.data.model.SavingsEntryType
import com.example.domain.FinanceAnalytics
import com.example.ui.FinanceDashboardState
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestMid
import com.example.ui.theme.GoldBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintGlow
import kotlin.math.roundToLong

@Composable
fun SavingsAccountScreen(
    state: FinanceDashboardState,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    onUpdateAutoSaveRule: (enabled: Boolean?, percent: Long?) -> Unit,
    onAddManualEntry: (title: String, amountCents: Long, entryType: SavingsEntryType) -> Unit,
    onDeleteSavingsEntry: (String) -> Unit,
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
    val autoSaveEnabled = state.settings.autoSaveEnabled
    val autoSavePercent = state.settings.autoSavePercent.coerceIn(0L, 50L)

    var manualSheetType by remember { mutableStateOf<SavingsEntryType?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // 2-Segment Wealth Switcher: Savings Account | Investments (IFRS Assets)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("wealth_vault_switcher")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VaultSegmentTab(
                    label = "Savings",
                    icon = Icons.Rounded.Savings,
                    selected = selectedSubTab == 0,
                    activeColor = MaterialTheme.colorScheme.primary,
                    onClick = { onSelectSubTab(0) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_tab_savings")
                )
                VaultSegmentTab(
                    label = "Investments",
                    icon = Icons.Rounded.TrendingUp,
                    selected = selectedSubTab == 1,
                    activeColor = Color(0xFF4F46E5),
                    onClick = { onSelectSubTab(1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_tab_investments")
                )
            }
        }

        Crossfade(
            targetState = selectedSubTab,
            label = "wealth_vault_crossfade",
            modifier = Modifier.weight(1f)
        ) { subTab ->
            if (subTab == 1) {
                InvestmentsAccountContent(
                    state = state,
                    onSaveInvestment = onSaveInvestment,
                    onDeleteInvestment = onDeleteInvestment,
                    onOpenOcrScanner = onOpenOcrScanner
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("savings_account_list"),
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
                        text = "Savings Account",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Auto-saved vault & configurable rules",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (autoSaveEnabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (autoSaveEnabled) "${autoSavePercent}% Rule ON" else "Paused",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (autoSaveEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Savings Vault Hero Card
        item {
            SavingsVaultHeroCard(
                balanceCents = state.savingsAccountBalanceCents,
                monthlyAutoSavedCents = state.monthlyAutoSavedCents,
                monthlyAutoSaveCount = state.monthlyAutoSaveCount,
                protectedSafeBalanceCents = state.monthlyRemainingCents,
                autoSaveEnabled = autoSaveEnabled,
                autoSavePercent = autoSavePercent,
                currencySymbol = symbol
            )
        }

        // Quick Actions: Deposit, Withdraw, Scan Doc
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SavingsActionTile(
                    icon = Icons.Rounded.Add,
                    label = "Deposit",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = { manualSheetType = SavingsEntryType.MANUAL_DEPOSIT },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("savings_deposit_btn")
                )
                SavingsActionTile(
                    icon = Icons.Rounded.Remove,
                    label = "Withdraw",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = { manualSheetType = SavingsEntryType.WITHDRAWAL },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("savings_withdraw_btn")
                )
                SavingsActionTile(
                    icon = Icons.Rounded.DocumentScanner,
                    label = "Scan Doc",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onOpenOcrScanner,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("savings_scan_doc_btn")
                )
            }
        }

        // Configurable Auto-Save Rules Card
        item {
            AutoSaveRulesCard(
                enabled = autoSaveEnabled,
                percent = autoSavePercent,
                currencySymbol = symbol,
                onToggleEnabled = { onUpdateAutoSaveRule(it, null) },
                onChangePercent = { onUpdateAutoSaveRule(null, it) }
            )
        }

        // Activity Ledger Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Savings Activity",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${state.savingsEntries.size} entries",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (state.savingsEntries.isEmpty()) {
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
                            imageVector = Icons.Rounded.Savings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Your Savings Vault is Ready",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Every time you log an expense, ${autoSavePercent}% will automatically be added here and protected from your Monthly Safe Balance.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.savingsEntries, key = { it.id }) { entry ->
                SavingsLedgerRow(
                    entry = entry,
                    currencySymbol = symbol,
                    onDelete = { onDeleteSavingsEntry(entry.id) }
                )
            }
        }
    }
            }
        }
    }

    manualSheetType?.let { type ->
        ManualSavingsEntrySheet(
            entryType = type,
            currentBalanceCents = state.savingsAccountBalanceCents,
            currencySymbol = symbol,
            onSave = { title, amountCents ->
                onAddManualEntry(title, amountCents, type)
            },
            onDismiss = { manualSheetType = null }
        )
    }
}

@Composable
private fun VaultSegmentTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavingsVaultHeroCard(
    balanceCents: Long,
    monthlyAutoSavedCents: Long,
    monthlyAutoSaveCount: Int,
    protectedSafeBalanceCents: Long,
    autoSaveEnabled: Boolean,
    autoSavePercent: Long,
    currencySymbol: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(ForestDeep, ForestMid, Color(0xFF0A3A2E))
                )
            )
            .testTag("savings_vault_hero_card")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = EmeraldBright.copy(alpha = 0.16f),
                radius = size.width * 0.44f,
                center = Offset(size.width * 0.9f, size.height * 0.15f)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        imageVector = Icons.Rounded.Savings,
                        contentDescription = null,
                        tint = MintGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "SAVINGS ACCOUNT BALANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintGlow
                    )
                }
                Surface(
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (autoSaveEnabled) "Auto-Save ${autoSavePercent}%" else "Auto-Save Off",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            AnimatedCurrencyText(
                amountCents = balanceCents,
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
                        text = "Auto-Saved This Month",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA7D4C8)
                    )
                    AnimatedCurrencyText(
                        amountCents = monthlyAutoSavedCents,
                        currencySymbol = currencySymbol,
                        style = MaterialTheme.typography.titleMedium,
                        color = MintGlow
                    )
                    Text(
                        text = "$monthlyAutoSaveCount expense${if (monthlyAutoSaveCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9AC9BC)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Monthly Safe Balance",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA7D4C8)
                    )
                    AnimatedCurrencyText(
                        amountCents = protectedSafeBalanceCents,
                        currencySymbol = currencySymbol,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (protectedSafeBalanceCents < 0L) Color(0xFFFCA5A5) else Color.White
                    )
                    Text(
                        text = "Protected after auto-save",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9AC9BC)
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsActionTile(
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
private fun AutoSaveRulesCard(
    enabled: Boolean,
    percent: Long,
    currencySymbol: String,
    onToggleEnabled: (Boolean) -> Unit,
    onChangePercent: (Long) -> Unit
) {
    var sliderPercent by remember(percent) {
        mutableFloatStateOf(percent.coerceIn(1L, 30L).toFloat())
    }
    val displayPct = sliderPercent.roundToLong().coerceIn(1L, 30L)
    val exampleExpense = 100L
    val exampleSaved = displayPct
    val exampleDeducted = exampleExpense + exampleSaved

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auto_save_rules_card")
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Auto-Save on Every Expense",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (enabled) {
                                "Automatically saves ${displayPct}% whenever you log an expense"
                            } else {
                                "Paused — new expenses will not auto-transfer"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("auto_save_toggle_switch")
                )
            }

            // Quick Percentage Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5L, 10L, 15L, 20L).forEach { preset ->
                    FilterChip(
                        selected = enabled && displayPct == preset,
                        enabled = enabled,
                        onClick = {
                            sliderPercent = preset.toFloat()
                            onChangePercent(preset)
                        },
                        label = {
                            Text(
                                text = "${preset}%",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auto_save_preset_${preset}")
                    )
                }
            }

            // Fine-grained Slider (1% - 30%)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custom Auto-Save Rate",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${displayPct}%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = sliderPercent,
                    onValueChange = { sliderPercent = it },
                    onValueChangeFinished = {
                        val target = sliderPercent.roundToLong().coerceIn(1L, 30L)
                        if (target != percent) onChangePercent(target)
                    },
                    enabled = enabled,
                    valueRange = 1f..30f,
                    steps = 28,
                    modifier = Modifier.testTag("auto_save_percent_slider")
                )
            }

            // Live Formula & Safe Balance Protection Explanation
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (enabled) {
                                "Example: ${currencySymbol}${exampleExpense} expense → +${currencySymbol}${exampleSaved} added to Savings"
                            } else {
                                "Rule currently paused"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (enabled) {
                                "${currencySymbol}${exampleDeducted} is reserved from your Monthly Safe Balance so your savings stay protected. Savings-category expenses are skipped automatically."
                            } else {
                                "Toggle Auto-Save back on anytime to automatically build savings on every purchase."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingsLedgerRow(
    entry: SavingsEntry,
    currencySymbol: String,
    onDelete: () -> Unit
) {
    val type = entry.entryTypeEnum()
    val isWithdrawal = type == SavingsEntryType.WITHDRAWAL
    val accent = when (type) {
        SavingsEntryType.AUTO_EXPENSE -> MaterialTheme.colorScheme.primary
        SavingsEntryType.MANUAL_DEPOSIT -> EmeraldBright
        SavingsEntryType.WITHDRAWAL -> CoralDanger
    }
    val icon = when (type) {
        SavingsEntryType.AUTO_EXPENSE -> Icons.Rounded.AutoAwesome
        SavingsEntryType.MANUAL_DEPOSIT -> Icons.Rounded.ArrowDownward
        SavingsEntryType.WITHDRAWAL -> Icons.Rounded.ArrowUpward
    }
    val subtitle = when (type) {
        SavingsEntryType.AUTO_EXPENSE ->
            "${entry.percentApplied}% Auto-Save • ${FinanceAnalytics.formatShortDate(entry.dateEpochMillis)}"
        SavingsEntryType.MANUAL_DEPOSIT ->
            "Manual Deposit • ${FinanceAnalytics.formatShortDate(entry.dateEpochMillis)}"
        SavingsEntryType.WITHDRAWAL ->
            "Withdrawal • ${FinanceAnalytics.formatShortDate(entry.dateEpochMillis)}"
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_entry_${entry.id}")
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
                    contentDescription = type.label,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = FinanceAnalytics.formatCurrency(
                    amountCents = entry.signedAmountCents(),
                    symbol = currencySymbol,
                    includeSign = true
                ),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isWithdrawal) CoralDanger else MaterialTheme.colorScheme.primary
            )
            if (type != SavingsEntryType.AUTO_EXPENSE) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_savings_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete savings entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualSavingsEntrySheet(
    entryType: SavingsEntryType,
    currentBalanceCents: Long,
    currencySymbol: String,
    onSave: (title: String, amountCents: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isWithdrawal = entryType == SavingsEntryType.WITHDRAWAL
    var amountText by remember { mutableStateOf("") }
    var titleText by remember {
        mutableStateOf(if (isWithdrawal) "Savings Withdrawal" else "Manual Savings Deposit")
    }

    val parsedCents = amountText
        .replace(",", "")
        .trim()
        .toDoubleOrNull()
        ?.takeIf { it > 0.0 && it <= 1_000_000_000.0 }
        ?.let { (it * 100.0).roundToLong().takeIf { c -> c > 0L } }

    val exceedsBalance = isWithdrawal && parsedCents != null && parsedCents > currentBalanceCents
    val canSave = parsedCents != null && titleText.trim().isNotEmpty()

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
                text = if (isWithdrawal) "Withdraw from Savings" else "Deposit to Savings Account",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Current Savings Balance: ${FinanceAnalytics.formatCurrency(currentBalanceCents, currencySymbol)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    .testTag("manual_savings_amount_input")
            )

            OutlinedTextField(
                value = titleText,
                onValueChange = { if (it.length <= 120) titleText = it },
                label = { Text("Description") },
                placeholder = { Text(if (isWithdrawal) "e.g., Emergency Car Repair" else "e.g., Bonus Transfer") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_savings_title_input")
            )

            if (exceedsBalance) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Note: This withdrawal exceeds your tracked Savings Account balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val cents = parsedCents ?: return@Button
                    onSave(titleText.trim(), cents)
                    onDismiss()
                },
                enabled = canSave,
                colors = if (isWithdrawal) {
                    ButtonDefaults.buttonColors(
                        containerColor = CoralDanger,
                        contentColor = Color.White
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("manual_savings_save_btn")
            ) {
                Text(
                    text = if (isWithdrawal) "Confirm Withdrawal" else "Add to Savings",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
