package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SemanticFinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val warning: Color,
    val warningContainer: Color
)

val LocalFinanceColors = staticCompositionLocalOf {
    SemanticFinanceColors(
        income = IncomeGreen,
        incomeContainer = IncomeGreenBg,
        expense = ExpenseRed,
        expenseContainer = ExpenseRedBg,
        warning = WarningAmber,
        warningContainer = WarningAmberBg
    )
}

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyPrimaryContainer,
    onPrimaryContainer = OnNavyPrimaryContainer,
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = TealSecondaryContainer,
    onSecondaryContainer = OnTealSecondaryContainer,
    tertiary = AmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = OnAmberTertiaryContainer,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    error = ExpenseRed,
    onError = Color.White,
    errorContainer = ExpenseRedBg,
    onErrorContainer = ExpenseRed
)

private val DarkColorScheme = darkColorScheme(
    primary = NavyPrimaryDark,
    onPrimary = Color(0xFF061A2E),
    primaryContainer = NavyPrimaryContainerDark,
    onPrimaryContainer = Color(0xFFD6E4F5),
    secondary = TealSecondaryDark,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = TealSecondaryContainerDark,
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = AmberTertiaryDark,
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = AmberTertiaryContainerDark,
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    error = ExpenseRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = ExpenseRedBgDark,
    onErrorContainer = Color(0xFFFEE2E2)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudentFinanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        SemanticFinanceColors(
            income = IncomeGreenDark,
            incomeContainer = IncomeGreenBgDark,
            expense = ExpenseRedDark,
            expenseContainer = ExpenseRedBgDark,
            warning = WarningAmberDark,
            warningContainer = WarningAmberBgDark
        )
    } else {
        SemanticFinanceColors(
            income = IncomeGreen,
            incomeContainer = IncomeGreenBg,
            expense = ExpenseRed,
            expenseContainer = ExpenseRedBg,
            warning = WarningAmber,
            warningContainer = WarningAmberBg
        )
    }

    CompositionLocalProvider(LocalFinanceColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
