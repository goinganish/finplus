package com.example.ocr

import com.example.data.SmartCategorizer
import com.example.data.model.BudgetCategory
import com.example.data.model.InvestmentAssetClass
import com.example.data.model.SmartRule
import com.example.domain.FinanceAnalytics
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

enum class OcrSourceType(val label: String) {
    CAMERA("Camera Photo"),
    GALLERY("Gallery Image"),
    PDF("PDF Document")
}

enum class OcrRecordType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    SAVINGS_DEPOSIT("Savings"),
    INVESTMENT("Invest")
}

data class ParsedFinancialDocument(
    val rawText: String,
    val sourceType: OcrSourceType,
    val suggestedRecordType: OcrRecordType,
    val title: String,
    val amountCents: Long?,
    val dateEpochMillis: Long,
    val dateDetected: Boolean,
    val suggestedCategoryId: String?,
    val suggestedCategoryName: String?,
    val suggestedAssetClass: InvestmentAssetClass? = null,
    val detectedSignals: List<String>,
    val confidenceLabel: String
)

/**
 * 100% deterministic, on-device financial document parser.
 * Extracts total amount, merchant/payer title, date, record destination (Expense / Income / Savings),
 * and budget category without transmitting receipt contents off the device.
 */
object FinancialDocumentParser {

    private val highPriorityAmountKeywords = listOf(
        "grand total", "net payable", "total payable", "amount payable", "payable amount",
        "amount paid", "total paid", "net pay", "net salary", "take home",
        "credited amount", "amount credited", "total amount", "invoice total",
        "bill total", "final amount", "total due", "balance due", "payment amount"
    )

    private val mediumPriorityAmountKeywords = listOf(
        "total", "amount", "paid", "payable", "salary", "credited",
        "deposit", "deposited", "received", "payment", "transferred", "subtotal"
    )

    private val lowPriorityAmountKeywords = listOf(
        "sub total", "subtotal", "tax", "vat", "gst", "cgst", "sgst", "tds",
        "discount", "change", "cash tendered", "tendered", "round off", "rounding",
        "qty", "quantity", "unit price", "rate", "mrp", "balance"
    )

    private val nonAmountLineMarkers = listOf(
        "invoice no", "inv no", "inv #", "bill no", "receipt no", "order no", "order id",
        "ref no", "reference", "utr", "txn id", "transaction id", "account no", "a/c no",
        "pan no", "vat no", "gstin", "tin", "reg no", "phone", "tel", "mobile", "fax",
        "zip", "postal", "pin code", "card no", "visa", "mastercard", "iban", "swift"
    )

    private val incomeKeywords = listOf(
        "payslip", "pay slip", "salary", "payroll", "net pay", "gross pay", "earnings",
        "credited", "amount credited", "payment received", "received from", "payout",
        "reimbursement", "dividend", "interest credited", "bonus", "remittance received",
        "freelance payout", "direct deposit", "salary credit", "income"
    )

    private val investmentKeywords = listOf(
        "contract note", "brokerage", "trade confirmation", "share purchase", "equity buy",
        "sip installment", "systematic investment", "mutual fund", "etf", "index fund",
        "units allotted", "allotment", "folio no", "demat", "meroshare", "nepse",
        "fixed deposit", "term deposit", "bond", "treasury", "debenture",
        "sovereign gold", "gold etf", "reit", "401k", "roth ira", "nps contribution",
        "cryptocurrency", "bitcoin", "ethereum"
    )

    private val savingsKeywords = listOf(
        "savings deposit", "saving deposit", "recurring deposit", "emergency fund",
        "transferred to savings", "savings account deposit", "vault deposit", "piggy"
    )

    private val genericHeaderLines = setOf(
        "invoice", "tax invoice", "vat invoice", "vat bill", "bill", "receipt",
        "payment receipt", "official receipt", "cash memo", "sales receipt",
        "customer copy", "merchant copy", "original", "duplicate", "statement",
        "welcome", "thank you", "thanks", "e-receipt", "ereceipt", "paid",
        "payment successful", "transaction successful", "payment confirmation"
    )

    private val titlePrefixes = listOf(
        "merchant", "paid to", "vendor", "billed by", "biller", "store",
        "from", "received from", "employer", "company", "payer", "beneficiary", "to"
    )

    private val currencyAmountRegex = Regex(
        """(?i)(?:(?:npr|nrs|rs\.?|inr|usd|eur|gbp|jpy|cad|aud|रु|₹|\$|€|£|¥)\s*)?(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d{1,9}\.\d{1,2}|\d{2,9})(?:\s*(?:npr|nrs|rs\.?|inr|usd|eur|gbp|jpy|/-|only))?"""
    )

    private val explicitCurrencyRegex = Regex(
        """(?i)(npr|nrs|rs\.?|inr|usd|eur|gbp|jpy|रु|₹|\$|€|£|¥|/-)"""
    )

    private val monthMap = mapOf(
        "jan" to Calendar.JANUARY, "january" to Calendar.JANUARY,
        "feb" to Calendar.FEBRUARY, "february" to Calendar.FEBRUARY,
        "mar" to Calendar.MARCH, "march" to Calendar.MARCH,
        "apr" to Calendar.APRIL, "april" to Calendar.APRIL,
        "may" to Calendar.MAY,
        "jun" to Calendar.JUNE, "june" to Calendar.JUNE,
        "jul" to Calendar.JULY, "july" to Calendar.JULY,
        "aug" to Calendar.AUGUST, "august" to Calendar.AUGUST,
        "sep" to Calendar.SEPTEMBER, "sept" to Calendar.SEPTEMBER, "september" to Calendar.SEPTEMBER,
        "oct" to Calendar.OCTOBER, "october" to Calendar.OCTOBER,
        "nov" to Calendar.NOVEMBER, "november" to Calendar.NOVEMBER,
        "dec" to Calendar.DECEMBER, "december" to Calendar.DECEMBER
    )

    fun parse(
        rawText: String,
        sourceType: OcrSourceType,
        categories: List<BudgetCategory>,
        smartRules: List<SmartRule>,
        nowMillis: Long = System.currentTimeMillis()
    ): ParsedFinancialDocument {
        val cleanedLines = rawText
            .lines()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }

        val fullLower = cleanedLines.joinToString("\n").lowercase(Locale.US)
        val signals = mutableListOf<String>()

        val (amountCents, amountSignal) = extractBestAmount(cleanedLines)
        if (amountSignal != null) signals += amountSignal

        val (dateMillis, dateDetected, dateSignal) = extractBestDate(cleanedLines, nowMillis)
        if (dateSignal != null) signals += dateSignal

        val (recordType, typeSignal) = classifyRecordType(fullLower)
        signals += typeSignal

        val title = extractTitle(cleanedLines, recordType)

        var suggestedCatId: String? = null
        var suggestedCatName: String? = null
        var suggestedAssetClass: InvestmentAssetClass? = null
        if (recordType == OcrRecordType.EXPENSE && categories.isNotEmpty()) {
            val suggestion = SmartCategorizer.suggestCategory(
                description = "$title ${cleanedLines.take(8).joinToString(" ")}",
                categories = categories,
                rules = smartRules
            )
            if (suggestion != null) {
                suggestedCatId = suggestion.category.id
                suggestedCatName = suggestion.category.name
                signals += "Category: ${suggestion.category.name}"
            }
        } else if (recordType == OcrRecordType.INVESTMENT) {
            suggestedAssetClass = FinanceAnalytics.inferInvestmentAssetClass("$title $fullLower")
            signals += "Asset Class: ${suggestedAssetClass.label}"
        }

        val confidence = when {
            amountCents != null && title.isNotBlank() && dateDetected -> "High confidence"
            amountCents != null && title.isNotBlank() -> "Good match"
            amountCents != null -> "Amount detected"
            else -> "Review & complete"
        }

        return ParsedFinancialDocument(
            rawText = rawText.trim(),
            sourceType = sourceType,
            suggestedRecordType = recordType,
            title = title,
            amountCents = amountCents,
            dateEpochMillis = dateMillis,
            dateDetected = dateDetected,
            suggestedCategoryId = suggestedCatId,
            suggestedCategoryName = suggestedCatName,
            suggestedAssetClass = suggestedAssetClass,
            detectedSignals = signals.distinct().take(4),
            confidenceLabel = confidence
        )
    }

    private data class AmountCandidate(
        val cents: Long,
        val score: Int,
        val reason: String
    )

    private fun extractBestAmount(lines: List<String>): Pair<Long?, String?> {
        val candidates = mutableListOf<AmountCandidate>()

        lines.forEachIndexed { index, line ->
            val lower = line.lowercase(Locale.US)
            if (nonAmountLineMarkers.any { lower.contains(it) }) return@forEachIndexed
            // Skip lines that look purely like a date (e.g. 2026-12-19 or 19/12/2026)
            if (Regex("""^\s*\d{1,4}[-/.]\d{1,2}[-/.]\d{2,4}\s*$""").matches(line)) return@forEachIndexed

            val prevLower = lines.getOrNull(index - 1)?.lowercase(Locale.US).orEmpty()
            val hasExplicitCurrency = explicitCurrencyRegex.containsMatchIn(line)

            val highMatch = highPriorityAmountKeywords.firstOrNull { lower.contains(it) }
                ?: highPriorityAmountKeywords.firstOrNull { prevLower.contains(it) && !containsNumber(prevLower) }
            val medMatch = mediumPriorityAmountKeywords.firstOrNull { lower.contains(it) }
                ?: mediumPriorityAmountKeywords.firstOrNull { prevLower.contains(it) && !containsNumber(prevLower) }
            val lowMatch = lowPriorityAmountKeywords.firstOrNull { lower.contains(it) }

            val matches = currencyAmountRegex.findAll(line).toList()
            matches.forEachIndexed { matchIdx, match ->
                val rawNum = match.groupValues[1]
                val numeric = rawNum.replace(",", "").toDoubleOrNull() ?: return@forEachIndexed
                if (numeric <= 0.0 || numeric > 1_000_000_000.0) return@forEachIndexed
                // Ignore likely standalone 4-digit years like 2024..2035 unless explicitly accompanied by currency or decimals
                val isLikelyYear = !rawNum.contains(".") && !rawNum.contains(",") &&
                    !hasExplicitCurrency && numeric in 1990.0..2040.0
                if (isLikelyYear) return@forEachIndexed
                // Ignore very long unformatted integer IDs (>= 8 digits without decimals/commas)
                if (!rawNum.contains(".") && !rawNum.contains(",") && rawNum.length >= 8) return@forEachIndexed

                val cents = (numeric * 100.0).roundToLong().takeIf { it > 0L } ?: return@forEachIndexed
                var score = 20
                var reason = "Extracted amount"

                if (highMatch != null) {
                    score += 100
                    reason = "Matched \"${highMatch.replaceFirstChar { it.uppercase() }}\""
                } else if (medMatch != null) {
                    score += 65
                    reason = "Matched \"${medMatch.replaceFirstChar { it.uppercase() }}\""
                }

                if (lowMatch != null && highMatch == null) {
                    score -= 40
                }
                if (hasExplicitCurrency) score += 28
                if (rawNum.contains(".")) score += 16
                if (rawNum.contains(",")) score += 10
                // On receipt lines with multiple numbers (qty, rate, total), the rightmost number is usually the total
                if (matchIdx == matches.lastIndex) score += 12
                // Totals tend to appear in the lower half of receipts/invoices
                if (index >= lines.size / 2) score += 8

                candidates += AmountCandidate(cents = cents, score = score, reason = reason)
            }
        }

        val best = candidates.maxWithOrNull(
            compareBy<AmountCandidate> { it.score }.thenBy { it.cents }
        ) ?: return null to null

        return best.cents to best.reason
    }

    private fun containsNumber(text: String): Boolean = text.any { it.isDigit() }

    private fun extractBestDate(lines: List<String>, nowMillis: Long): Triple<Long, Boolean, String?> {
        val isoRegex = Regex("""\b(20\d{2})[-/.](\d{1,2})[-/.](\d{1,2})\b""")
        val dmyRegex = Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](20\d{2}|\d{2})\b""")
        val textMonthFirstRegex = Regex("""(?i)\b([a-z]{3,9})\.?\s+(\d{1,2})(?:st|nd|rd|th)?,?\s+(20\d{2})\b""")
        val textDayFirstRegex = Regex("""(?i)\b(\d{1,2})(?:st|nd|rd|th)?\s+([a-z]{3,9})\.?,?\s+(20\d{2})\b""")

        for (line in lines) {
            isoRegex.find(line)?.let { m ->
                val y = m.groupValues[1].toIntOrNull()
                val mo = m.groupValues[2].toIntOrNull()
                val d = m.groupValues[3].toIntOrNull()
                buildLocalNoonMillis(y, mo, d)?.let { millis ->
                    return Triple(millis, true, "Date detected (${m.value})")
                }
            }
            textMonthFirstRegex.find(line)?.let { m ->
                val moIdx = monthMap[m.groupValues[1].lowercase(Locale.US)]
                val d = m.groupValues[2].toIntOrNull()
                val y = m.groupValues[3].toIntOrNull()
                buildLocalNoonMillis(y, moIdx?.plus(1), d)?.let { millis ->
                    return Triple(millis, true, "Date detected (${m.value})")
                }
            }
            textDayFirstRegex.find(line)?.let { m ->
                val d = m.groupValues[1].toIntOrNull()
                val moIdx = monthMap[m.groupValues[2].lowercase(Locale.US)]
                val y = m.groupValues[3].toIntOrNull()
                buildLocalNoonMillis(y, moIdx?.plus(1), d)?.let { millis ->
                    return Triple(millis, true, "Date detected (${m.value})")
                }
            }
            dmyRegex.find(line)?.let { m ->
                val p1 = m.groupValues[1].toIntOrNull()
                val p2 = m.groupValues[2].toIntOrNull()
                val rawYear = m.groupValues[3].toIntOrNull()
                val y = if (rawYear != null && rawYear < 100) 2000 + rawYear else rawYear
                if (p1 != null && p2 != null) {
                    val (day, month) = when {
                        p1 > 12 -> p1 to p2
                        p2 > 12 -> p2 to p1
                        else -> p1 to p2 // Default DD/MM/YYYY common on bills/invoices
                    }
                    buildLocalNoonMillis(y, month, day)?.let { millis ->
                        return Triple(millis, true, "Date detected (${m.value})")
                    }
                }
            }
        }
        return Triple(nowMillis, false, null)
    }

    private fun buildLocalNoonMillis(year: Int?, month1Based: Int?, day: Int?): Long? {
        if (year == null || month1Based == null || day == null) return null
        if (year !in 2000..2100 || month1Based !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return runCatching { cal.timeInMillis }.getOrNull()
    }

    private fun classifyRecordType(fullLower: String): Pair<OcrRecordType, String> {
        val investHit = investmentKeywords.firstOrNull { fullLower.contains(it) }
        if (investHit != null) {
            return OcrRecordType.INVESTMENT to "Fits Investments (\"$investHit\")"
        }

        val savingsHit = savingsKeywords.firstOrNull { fullLower.contains(it) }
        if (savingsHit != null) {
            return OcrRecordType.SAVINGS_DEPOSIT to "Fits Savings (\"$savingsHit\")"
        }

        val incomeHit = incomeKeywords.firstOrNull { fullLower.contains(it) }
        if (incomeHit != null) {
            return OcrRecordType.INCOME to "Fits Income (\"$incomeHit\")"
        }

        return OcrRecordType.EXPENSE to "Fits Expense (bill / receipt)"
    }

    private fun extractTitle(lines: List<String>, recordType: OcrRecordType): String {
        // 1. Look for explicit labeled lines such as "Paid to: Starbucks" or "Employer: Acme Corp"
        for (line in lines.take(16)) {
            val colonIdx = line.indexOf(':')
            if (colonIdx in 2..20) {
                val label = line.substring(0, colonIdx).trim().lowercase(Locale.US)
                val value = line.substring(colonIdx + 1).trim()
                if (titlePrefixes.any { label == it || label.endsWith(it) } && isGoodTitleCandidate(value)) {
                    return cleanTitle(value)
                }
            }
        }

        // 2. Otherwise inspect the top header lines for the merchant/institution name
        for (line in lines.take(8)) {
            val normalizedLower = line.lowercase(Locale.US).replace(Regex("[^a-z\\s-]"), "").trim()
            if (normalizedLower in genericHeaderLines) continue
            if (nonAmountLineMarkers.any { normalizedLower.contains(it) }) continue
            if (isGoodTitleCandidate(line)) {
                return cleanTitle(line)
            }
        }

        return when (recordType) {
            OcrRecordType.INCOME -> "Scanned Income"
            OcrRecordType.SAVINGS_DEPOSIT -> "Scanned Savings Deposit"
            OcrRecordType.INVESTMENT -> "Scanned Investment"
            OcrRecordType.EXPENSE -> "Scanned Receipt"
        }
    }

    private fun isGoodTitleCandidate(raw: String): Boolean {
        val text = raw.trim()
        if (text.length !in 3..64) return false
        val lower = text.lowercase(Locale.US)
        if (lower.startsWith("http") || lower.contains("www.") || lower.contains("@")) return false
        val letterCount = text.count { it.isLetter() }
        val digitCount = text.count { it.isDigit() }
        if (letterCount < 3) return false
        if (digitCount > letterCount) return false
        return true
    }

    private fun cleanTitle(raw: String): String =
        raw.replace(Regex("[*_=#|]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(80)
}
