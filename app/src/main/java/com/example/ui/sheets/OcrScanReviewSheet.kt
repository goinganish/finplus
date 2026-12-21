package com.example.ui.sheets

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.BudgetCategory
import com.example.data.model.IncomeFrequency
import com.example.data.model.InvestmentAssetClass
import com.example.data.model.SmartRule
import com.example.domain.FinanceAnalytics
import com.example.ocr.FinancialDocumentParser
import com.example.ocr.OcrRecordType
import com.example.ocr.OcrSourceType
import com.example.ocr.OnDeviceOcrEngine
import com.example.ocr.ParsedFinancialDocument
import com.example.ui.components.CategoryIcons
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.roundToLong

private fun parseOcrAmountCents(raw: String): Long? {
    val clean = raw.replace(",", "").trim()
    val value = clean.toDoubleOrNull() ?: return null
    if (value <= 0.0 || value > 1_000_000_000.0) return null
    return (value * 100.0).roundToLong().takeIf { it > 0L }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScanReviewSheet(
    categories: List<BudgetCategory>,
    smartRules: List<SmartRule>,
    currencySymbol: String,
    autoSaveEnabled: Boolean,
    autoSavePercent: Long,
    onSaveExpense: (
        title: String,
        amountCents: Long,
        category: BudgetCategory,
        dateEpochMillis: Long,
        note: String?,
        autoCategorized: Boolean
    ) -> Unit,
    onSaveIncome: (
        title: String,
        amountCents: Long,
        recurring: Boolean,
        frequency: IncomeFrequency,
        dateEpochMillis: Long,
        note: String?
    ) -> Unit,
    onSaveSavingsDeposit: (
        title: String,
        amountCents: Long,
        dateEpochMillis: Long
    ) -> Unit,
    onSaveInvestment: (
        title: String,
        amountCents: Long,
        assetClass: InvestmentAssetClass,
        dateEpochMillis: Long,
        note: String?,
        recordAsExpense: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isScanning by remember { mutableStateOf(false) }
    var scanningLabel by remember { mutableStateOf("Reading text on device...") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var parsedDoc by remember { mutableStateOf<ParsedFinancialDocument?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    // Editable Review State
    var selectedRecordType by remember { mutableStateOf(OcrRecordType.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var titleText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id ?: "") }
    var selectedAssetClass by remember { mutableStateOf(InvestmentAssetClass.EQUITIES) }
    var recordInvestmentAsExpense by remember { mutableStateOf(false) }
    var incomeRecurring by remember { mutableStateOf(false) }
    var incomeFrequency by remember { mutableStateOf(IncomeFrequency.MONTHLY) }
    var showRawText by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            OnDeviceOcrEngine.cleanupTempFile(pendingCameraFile)
        }
    }

    fun applyParsedDocument(doc: ParsedFinancialDocument) {
        parsedDoc = doc
        selectedRecordType = doc.suggestedRecordType
        amountText = doc.amountCents?.let { String.format(Locale.US, "%.2f", it / 100.0) } ?: ""
        titleText = doc.title
        dateMillis = doc.dateEpochMillis
        selectedCategoryId = doc.suggestedCategoryId ?: categories.firstOrNull()?.id ?: ""
        selectedAssetClass = doc.suggestedAssetClass ?: FinanceAnalytics.inferInvestmentAssetClass(doc.rawText)
        recordInvestmentAsExpense = false
        noteText = "Scanned via ${doc.sourceType.label}"
        incomeRecurring = doc.title.contains("salary", ignoreCase = true) ||
            doc.rawText.contains("payroll", ignoreCase = true) ||
            doc.rawText.contains("payslip", ignoreCase = true)
        incomeFrequency = IncomeFrequency.MONTHLY
        showRawText = false
        errorMessage = null
    }

    fun runImageOcr(uri: android.net.Uri, sourceType: OcrSourceType, tempFileToDelete: File? = null) {
        scope.launch {
            isScanning = true
            scanningLabel = "Extracting text from ${sourceType.label.lowercase(Locale.US)}..."
            errorMessage = null
            try {
                val ocrResult = OnDeviceOcrEngine.extractTextFromImageUri(context, uri)
                ocrResult.fold(
                    onSuccess = { text ->
                        val parsed = FinancialDocumentParser.parse(
                            rawText = text,
                            sourceType = sourceType,
                            categories = categories,
                            smartRules = smartRules
                        )
                        applyParsedDocument(parsed)
                    },
                    onFailure = { err ->
                        errorMessage = err.localizedMessage ?: "Could not extract text from image"
                    }
                )
            } finally {
                OnDeviceOcrEngine.cleanupTempFile(tempFileToDelete)
                if (tempFileToDelete == pendingCameraFile) {
                    pendingCameraFile = null
                }
                isScanning = false
            }
        }
    }

    fun runPdfOcr(uri: android.net.Uri) {
        scope.launch {
            isScanning = true
            scanningLabel = "Rendering PDF invoice on device..."
            errorMessage = null
            try {
                val ocrResult = OnDeviceOcrEngine.extractTextFromPdfUri(context, uri)
                ocrResult.fold(
                    onSuccess = { text ->
                        val parsed = FinancialDocumentParser.parse(
                            rawText = text,
                            sourceType = OcrSourceType.PDF,
                            categories = categories,
                            smartRules = smartRules
                        )
                        applyParsedDocument(parsed)
                    },
                    onFailure = { err ->
                        errorMessage = err.localizedMessage ?: "Could not extract text from PDF"
                    }
                )
            } finally {
                isScanning = false
            }
        }
    }

    // 1. Gallery Picker (Zero-permission Android Photo Picker)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runImageOcr(uri, OcrSourceType.GALLERY)
        }
    }

    // 2. PDF Document Picker (Zero-permission Storage Access Framework)
    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runPdfOcr(uri)
        }
    }

    // 3. Camera Capture with private cache FileProvider
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val file = pendingCameraFile
        if (captured && file != null && file.exists()) {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            runImageOcr(uri, OcrSourceType.CAMERA, tempFileToDelete = file)
        } else {
            OnDeviceOcrEngine.cleanupTempFile(file)
            pendingCameraFile = null
        }
    }

    fun launchCameraCapture() {
        runCatching {
            OnDeviceOcrEngine.cleanupTempFile(pendingCameraFile)
            val (file, uri) = OnDeviceOcrEngine.createTempCameraCaptureFile(context)
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            errorMessage = "Could not open camera: ${err.localizedMessage ?: "camera unavailable"}"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            errorMessage = "Camera permission is needed to snap bills. You can still scan from Gallery or PDF."
        }
    }

    fun requestCameraAndCapture() {
        val hasCameraPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPerm) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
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

    val parsedCents = parseOcrAmountCents(amountText)
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
    val canSave = when (selectedRecordType) {
        OcrRecordType.EXPENSE -> parsedCents != null && titleText.trim().isNotEmpty() && selectedCategory != null
        OcrRecordType.INCOME,
        OcrRecordType.SAVINGS_DEPOSIT,
        OcrRecordType.INVESTMENT -> parsedCents != null && titleText.trim().isNotEmpty()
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
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = if (parsedDoc == null) "Smart Document Scanner" else "Review Extracted Details",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                if (parsedDoc != null && !isScanning) {
                    TextButton(
                        onClick = {
                            parsedDoc = null
                            errorMessage = null
                        },
                        modifier = Modifier.testTag("ocr_rescan_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rescan")
                    }
                }
            }

            // Offline Privacy Guarantee Pill
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "100% Private On-Device OCR • Works offline, documents never leave your phone",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (isScanning) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = scanningLabel,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Detecting amounts, merchant, date, and where it fits in FinPulse...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (parsedDoc == null) {
                // Stage 1: Document Source Picker
                Text(
                    text = "Scan any invoice, bill, payment receipt, or salary slip. You can review and edit every field before saving.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OcrSourceCard(
                    icon = Icons.Rounded.CameraAlt,
                    title = "Capture Photo with Camera",
                    subtitle = "Snap a paper bill, restaurant receipt, or utility slip",
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { requestCameraAndCapture() },
                    modifier = Modifier.testTag("ocr_source_camera")
                )

                OcrSourceCard(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "Choose Image from Gallery",
                    subtitle = "Pick a payment screenshot, e-receipt, or bank transfer slip",
                    accentColor = Color(0xFF2563EB),
                    onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("ocr_source_gallery")
                )

                OcrSourceCard(
                    icon = Icons.Rounded.PictureAsPdf,
                    title = "Import PDF Invoice or Bill",
                    subtitle = "Extract totals and dates from digital PDF bills or payslips",
                    accentColor = Color(0xFFD97706),
                    onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.testTag("ocr_source_pdf")
                )

                AnimatedVisibility(visible = errorMessage != null) {
                    errorMessage?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            } else {
                // Stage 2: Extracted Summary + Editable Review Form
                val doc = parsedDoc!!

                // Detection Signals Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Extracted from ${doc.sourceType.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = doc.confidenceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (doc.detectedSignals.isNotEmpty()) {
                            Text(
                                text = doc.detectedSignals.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Expandable Raw Extracted Text Viewer
                        Surface(
                            onClick = { showRawText = !showRawText },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ocr_toggle_raw_text")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showRawText) "Hide Raw Extracted Text" else "View Raw Extracted Text (${doc.rawText.lines().size} lines)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = if (showRawText) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = showRawText,
                            enter = fadeIn() + expandVertically()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = doc.rawText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // "Where It Fits" 4-Way Destination Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Where should this be recorded?",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OcrRecordType.entries.forEach { dest ->
                            val isSelected = selectedRecordType == dest
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedRecordType = dest },
                                label = {
                                    Text(
                                        text = if (dest == doc.suggestedRecordType) "${dest.label} ★" else dest.label,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("ocr_dest_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                // Editable Amount Field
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
                        .testTag("ocr_amount_input")
                )

                // Editable Title / Merchant / Payer Field
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { if (it.length <= 120) titleText = it },
                    label = {
                        Text(
                            when (selectedRecordType) {
                                OcrRecordType.EXPENSE -> "Merchant or Bill Description"
                                OcrRecordType.INCOME -> "Income Source / Payer"
                                OcrRecordType.SAVINGS_DEPOSIT -> "Savings Deposit Label"
                                OcrRecordType.INVESTMENT -> "Asset / Security / Fund Name"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ocr_title_input")
                )

                // Date Selector
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Date: ${FinanceAnalytics.formatShortDate(dateMillis)}")
                }

                // Destination-Specific Options
                when (selectedRecordType) {
                    OcrRecordType.EXPENSE -> {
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
                                    onClick = { selectedCategoryId = cat.id },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = CategoryIcons.iconFor(cat.iconKey),
                                            contentDescription = null,
                                            tint = Color(cat.colorHex),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    label = { Text(cat.name) },
                                    modifier = Modifier.testTag("ocr_cat_${cat.id}")
                                )
                            }
                        }

                        // Live Auto-Save or IFRS Capitalization Preview Banner when saving as Expense
                        val isInvestmentCat = selectedCategory != null && FinanceAnalytics.isInvestmentCategory(selectedCategory)
                        val autoSaveCents = if (parsedCents != null && selectedCategory != null) {
                            FinanceAnalytics.computeAutoSaveCents(
                                amountCents = parsedCents,
                                autoSaveEnabled = autoSaveEnabled,
                                autoSavePercent = autoSavePercent,
                                isSavingsCategory = FinanceAnalytics.isSavingsCategory(selectedCategory)
                            )
                        } else 0L

                        AnimatedVisibility(visible = isInvestmentCat && parsedCents != null) {
                            Surface(
                                color = Color(0xFF6366F1).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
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
                                    Text(
                                        text = "IFRS Rule: Logged in Investments budget & auto-capitalized into your Investment Assets account (10% auto-save skipped).",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = !isInvestmentCat && autoSaveCents > 0L) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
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
                                    Text(
                                        text = "Auto-Save (${autoSavePercent}%): +${FinanceAnalytics.formatCurrency(autoSaveCents, currencySymbol)} will be added to your Savings Account",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { if (it.length <= 240) noteText = it },
                            label = { Text("Note (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OcrRecordType.INCOME -> {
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
                                        Text("Recurring Income", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "Turn on for recurring salary slips",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = incomeRecurring,
                                    onCheckedChange = { incomeRecurring = it }
                                )
                            }
                        }
                        AnimatedVisibility(visible = incomeRecurring) {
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
                                        selected = incomeFrequency == freq,
                                        onClick = { incomeFrequency = freq },
                                        label = { Text(freq.label) }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { if (it.length <= 240) noteText = it },
                            label = { Text("Note (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OcrRecordType.SAVINGS_DEPOSIT -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "This deposit will be added directly to your FinPulse Savings Account ledger.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    OcrRecordType.INVESTMENT -> {
                        Text(
                            text = "IFRS Asset Class",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(InvestmentAssetClass.entries, key = { it.name }) { assetClass ->
                                FilterChip(
                                    selected = selectedAssetClass == assetClass,
                                    onClick = { selectedAssetClass = assetClass },
                                    label = { Text(assetClass.label) },
                                    modifier = Modifier.testTag("ocr_asset_${assetClass.name.lowercase()}")
                                )
                            }
                        }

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
                                        imageVector = Icons.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = Color(0xFF4F46E5)
                                    )
                                    Column {
                                        Text(
                                            text = "Also log under Investments expense",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = if (recordInvestmentAsExpense) {
                                                "Counted in your Investments % budget AND capitalized into Investment Assets (no double-count)"
                                            } else {
                                                "Pure Asset Account (IAS 7 Investing Outflow — excluded from living expenses)"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = recordInvestmentAsExpense,
                                    onCheckedChange = { recordInvestmentAsExpense = it },
                                    modifier = Modifier.testTag("ocr_invest_as_expense_switch")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { if (it.length <= 240) noteText = it },
                            label = { Text("Note (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Save Confirmed Record CTA
                Button(
                    onClick = {
                        val cents = parsedCents ?: return@Button
                        val cleanTitle = titleText.trim()
                        val cleanNote = noteText.trim().takeIf { it.isNotEmpty() }
                        when (selectedRecordType) {
                            OcrRecordType.EXPENSE -> {
                                val cat = selectedCategory ?: return@Button
                                onSaveExpense(
                                    cleanTitle,
                                    cents,
                                    cat,
                                    dateMillis,
                                    cleanNote,
                                    doc.suggestedCategoryId == cat.id
                                )
                            }
                            OcrRecordType.INCOME -> {
                                onSaveIncome(
                                    cleanTitle,
                                    cents,
                                    incomeRecurring,
                                    if (incomeRecurring) incomeFrequency else IncomeFrequency.ONCE,
                                    dateMillis,
                                    cleanNote
                                )
                            }
                            OcrRecordType.SAVINGS_DEPOSIT -> {
                                onSaveSavingsDeposit(cleanTitle, cents, dateMillis)
                            }
                            OcrRecordType.INVESTMENT -> {
                                onSaveInvestment(
                                    cleanTitle,
                                    cents,
                                    selectedAssetClass,
                                    dateMillis,
                                    cleanNote,
                                    recordInvestmentAsExpense
                                )
                            }
                        }
                        onDismiss()
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("ocr_confirm_save_button")
                ) {
                    Text(
                        text = when (selectedRecordType) {
                            OcrRecordType.EXPENSE -> "Save to Expenses"
                            OcrRecordType.INCOME -> "Save to Income"
                            OcrRecordType.SAVINGS_DEPOSIT -> "Add to Savings Account"
                            OcrRecordType.INVESTMENT ->
                                if (recordInvestmentAsExpense) "Log Expense & Capitalize Asset"
                                else "Add to Investment Assets"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun OcrSourceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
