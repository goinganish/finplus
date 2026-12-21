package com.example.data

import com.example.data.model.BudgetCategory
import com.example.data.model.SmartRule

data class CategorySuggestion(
    val category: BudgetCategory,
    val reason: String,
    val fromLearnedRule: Boolean,
    val matchedKeyword: String
)

/**
 * Smart budgeting categorization engine:
 * 1. Matches enabled user-created rules first (highest priority).
 * 2. Matches auto-learned merchant/keyword patterns trained from the user's past expenses.
 * 3. Falls back to built-in common merchant heuristics mapped onto the user's active categories.
 */
object SmartCategorizer {

    private val stopWords = setOf(
        "the", "and", "for", "with", "from", "at", "to", "in", "on", "of",
        "a", "an", "my", "bill", "payment", "pay", "paid", "purchase", "buy",
        "bought", "order", "fee", "charge", "monthly", "daily", "weekly", "store"
    )

    private val starterHeuristics: Map<String, List<String>> = mapOf(
        "restaurant" to listOf(
            "coffee", "starbucks", "cafe", "latte", "espresso", "tea", "boba",
            "lunch", "dinner", "breakfast", "brunch", "pizza", "burger", "sushi",
            "taco", "chipotle", "mcdonald", "subway", "doordash", "ubereats",
            "grubhub", "grocery", "groceries", "supermarket", "whole foods",
            "trader joe", "costco", "walmart", "bakery", "restaurant", "diner",
            "snack", "drink", "bar"
        ),
        "directions_car" to listOf(
            "uber", "lyft", "taxi", "cab", "metro", "subway", "bus", "train",
            "transit", "gas", "fuel", "shell", "chevron", "exxon", "parking",
            "toll", "flight", "airline", "auto", "car wash", "tire", "ev charge"
        ),
        "home" to listOf(
            "rent", "mortgage", "lease", "hoa", "landlord", "apartment",
            "furniture", "ikea", "home depot", "lowe", "repair", "cleaning"
        ),
        "bolt" to listOf(
            "electric", "electricity", "water", "internet", "wifi", "comcast",
            "xfinity", "verizon", "att", "t-mobile", "phone", "mobile",
            "utility", "utilities", "heating", "sewer", "trash"
        ),
        "shopping_bag" to listOf(
            "amazon", "target", "nike", "zara", "uniqlo", "h&m", "apple",
            "best buy", "clothes", "shoes", "shirt", "jacket", "mall", "shop",
            "etsy", "ebay", "sephora", "cosmetics", "gift"
        ),
        "movie" to listOf(
            "netflix", "spotify", "hulu", "disney", "youtube", "cinema",
            "movie", "theater", "concert", "ticket", "game", "steam",
            "playstation", "xbox", "bowling", "museum", "book", "kindle"
        ),
        "favorite" to listOf(
            "pharmacy", "cvs", "walgreens", "doctor", "dentist", "clinic",
            "hospital", "medicine", "prescription", "gym", "fitness", "yoga",
            "pilates", "therapy", "vitamins", "dental", "optical"
        ),
        "savings" to listOf(
            "savings", "emergency fund", "vault", "piggy", "reserve", "rainy day"
        ),
        "trending_up" to listOf(
            "invest", "investment", "stock", "stocks", "share", "shares", "equity",
            "etf", "index fund", "mutual fund", "sip", "bond", "debenture",
            "fixed deposit", "term deposit", "treasury", "gold", "silver", "reit",
            "real estate", "crypto", "bitcoin", "ethereum", "401k", "ira", "nps",
            "pension", "provident", "vanguard", "fidelity", "robinhood", "schwab",
            "broker", "demat", "meroshare", "nepse", "dividend", "portfolio", "asset"
        )
    )

    fun suggestCategory(
        description: String,
        categories: List<BudgetCategory>,
        rules: List<SmartRule>
    ): CategorySuggestion? {
        val normalized = normalizeInput(description)
        if (normalized.length < 2 || categories.isEmpty()) return null

        val categoryById = categories.associateBy { it.id }

        // 1. Check enabled custom user-defined rules first (longest keyword wins)
        val enabledCustomRules = rules
            .filter { it.enabled && !it.autoLearned && it.keyword.isNotBlank() }
            .sortedByDescending { it.keyword.length }

        for (rule in enabledCustomRules) {
            val kw = normalizeInput(rule.keyword)
            if (kw.isNotEmpty() && normalized.contains(kw)) {
                val cat = categoryById[rule.categoryId]
                    ?: categories.firstOrNull { it.name.equals(rule.categoryName, ignoreCase = true) }
                if (cat != null) {
                    return CategorySuggestion(
                        category = cat,
                        reason = "Smart rule: \"${rule.keyword}\"",
                        fromLearnedRule = false,
                        matchedKeyword = rule.keyword
                    )
                }
            }
        }

        // 2. Check enabled auto-learned rules (weighted by specificity & matchCount)
        val enabledLearnedRules = rules
            .filter { it.enabled && it.autoLearned && it.keyword.isNotBlank() }
            .sortedWith(
                compareByDescending<SmartRule> { it.matchCount }
                    .thenByDescending { it.keyword.length }
            )

        for (rule in enabledLearnedRules) {
            val kw = normalizeInput(rule.keyword)
            if (kw.isNotEmpty() && (normalized == kw || normalized.contains(kw))) {
                val cat = categoryById[rule.categoryId]
                    ?: categories.firstOrNull { it.name.equals(rule.categoryName, ignoreCase = true) }
                if (cat != null) {
                    val countSuffix = if (rule.matchCount > 1) " (${rule.matchCount}x)" else ""
                    return CategorySuggestion(
                        category = cat,
                        reason = "Learned pattern$countSuffix",
                        fromLearnedRule = true,
                        matchedKeyword = rule.keyword
                    )
                }
            }
        }

        // 3. Fallback starter heuristics mapped onto user's categories
        for ((iconKey, keywords) in starterHeuristics) {
            val matchedKw = keywords.firstOrNull { normalized.contains(it) } ?: continue
            val cat = categories.firstOrNull { it.iconKey == iconKey }
                ?: categories.firstOrNull { it.name.lowercase().contains(matchedKw) }
            if (cat != null) {
                return CategorySuggestion(
                    category = cat,
                    reason = "Smart suggestion for \"$matchedKw\"",
                    fromLearnedRule = false,
                    matchedKeyword = matchedKw
                )
            }
        }

        return null
    }

    /**
     * Extracts the primary learnable keyword from an expense description so future
     * entries with the same merchant or phrase auto-categorize immediately.
     */
    fun extractLearnableKeyword(description: String): String? {
        val cleaned = normalizeInput(description)
        if (cleaned.length < 3) return null

        val tokens = cleaned
            .split(" ")
            .map { it.trim() }
            .filter { it.length >= 3 && it !in stopWords && !it.all { ch -> ch.isDigit() } }

        return when {
            tokens.isEmpty() -> cleaned.take(40)
            tokens.size == 1 -> tokens.first().take(40)
            else -> tokens.take(2).joinToString(" ").take(40)
        }
    }

    fun normalizeInput(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9&\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
