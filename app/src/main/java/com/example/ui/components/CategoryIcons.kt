package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.BudgetHealthStatus
import com.example.domain.FinanceAnalytics
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToLong

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object CategoryIcons {
    val allOptions = listOf(
        CategoryIconOption("home", "Housing", Icons.Rounded.Home),
        CategoryIconOption("restaurant", "Food", Icons.Rounded.Restaurant),
        CategoryIconOption("directions_car", "Transport", Icons.Rounded.DirectionsCar),
        CategoryIconOption("bolt", "Utilities", Icons.Rounded.Bolt),
        CategoryIconOption("shopping_bag", "Shopping", Icons.Rounded.ShoppingBag),
        CategoryIconOption("movie", "Fun", Icons.Rounded.Movie),
        CategoryIconOption("favorite", "Health", Icons.Rounded.Favorite),
        CategoryIconOption("savings", "Savings", Icons.Rounded.Savings),
        CategoryIconOption("trending_up", "Invest", Icons.Rounded.TrendingUp),
        CategoryIconOption("local_cafe", "Coffee", Icons.Rounded.LocalCafe),
        CategoryIconOption("subscriptions", "Subs", Icons.Rounded.Subscriptions),
        CategoryIconOption("school", "Education", Icons.Rounded.School),
        CategoryIconOption("flight", "Travel", Icons.Rounded.Flight),
        CategoryIconOption("pets", "Pets", Icons.Rounded.Pets),
        CategoryIconOption("category", "Other", Icons.Rounded.Category)
    )

    fun iconFor(key: String): ImageVector =
        allOptions.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Category
}

@Composable
fun CategoryAvatar(
    iconKey: String,
    colorHex: Long,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val accent = Color(colorHex)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = CategoryIcons.iconFor(iconKey),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun AnimatedCurrencyText(
    amountCents: Long,
    currencySymbol: String,
    style: TextStyle,
    color: Color = MaterialTheme.colorScheme.onSurface,
    includeSign: Boolean = false,
    modifier: Modifier = Modifier
) {
    val animatedCents by animateFloatAsState(
        targetValue = amountCents.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "currency_anim"
    )
    Text(
        text = FinanceAnalytics.formatCurrency(
            amountCents = animatedCents.roundToLong(),
            symbol = currencySymbol,
            includeSign = includeSign
        ),
        style = style.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
        color = color,
        modifier = modifier
    )
}

@Composable
fun AnimatedBudgetProgressBar(
    usageRatio: Float,
    status: BudgetHealthStatus,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    height: Dp = 8.dp
) {
    val targetFraction = usageRatio.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "budget_bar"
    )
    val fillColor = when (status) {
        BudgetHealthStatus.EXCEEDED -> CoralDanger
        BudgetHealthStatus.NEAR_LIMIT -> GoldAccent
        BudgetHealthStatus.HEALTHY -> EmeraldBright
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedFraction)
                .clip(RoundedCornerShape(height))
                .background(fillColor)
        )
    }
}

@Composable
fun SmartBadgeIcon(tint: Color = MaterialTheme.colorScheme.primary) {
    Icon(
        imageVector = Icons.Rounded.AutoAwesome,
        contentDescription = "Smart Rule",
        tint = tint,
        modifier = Modifier.size(14.dp)
    )
}
