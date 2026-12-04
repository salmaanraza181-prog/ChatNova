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
data class ThemePresetSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentDark: Color,
    val accentLight: Color,
    val glow: Color,
    val darkBg: Color,
    val darkSurface: Color,
    val darkElevated: Color,
    val darkOutgoingBubble: Color,
    val lightOutgoingBubble: Color
)

val ChatNovaThemePresets = listOf(
    ThemePresetSpec(
        id = "OBSIDIAN_EMERALD",
        title = "Obsidian Emerald",
        subtitle = "Signature pitch-black & neon emerald",
        accentDark = NeonEmerald,
        accentLight = EmeraldLightPrimary,
        glow = SoftGreenGlow,
        darkBg = DeepBlack,
        darkSurface = CharcoalSurface,
        darkElevated = CharcoalElevated,
        darkOutgoingBubble = EmeraldBubbleDark,
        lightOutgoingBubble = OutgoingBubbleLight
    ),
    ThemePresetSpec(
        id = "MIDNIGHT_SAPPHIRE",
        title = "Midnight Sapphire",
        subtitle = "Deep navy obsidian & electric cobalt",
        accentDark = AccentSapphire,
        accentLight = Color(0xFF2563EB),
        glow = Color(0xFF60A5FA),
        darkBg = Color(0xFF060A12),
        darkSurface = Color(0xFF0E1522),
        darkElevated = Color(0xFF172133),
        darkOutgoingBubble = Color(0xFF122C4F),
        lightOutgoingBubble = Color(0xFFDCEAFE)
    ),
    ThemePresetSpec(
        id = "ROYAL_AMETHYST",
        title = "Royal Amethyst",
        subtitle = "Velvet dark charcoal & ultraviolet",
        accentDark = AccentAmethyst,
        accentLight = Color(0xFF7E22CE),
        glow = Color(0xFFC084FC),
        darkBg = Color(0xFF0B0712),
        darkSurface = Color(0xFF151022),
        darkElevated = Color(0xFF211A33),
        darkOutgoingBubble = Color(0xFF2D1B4E),
        lightOutgoingBubble = Color(0xFFF0E4FF)
    ),
    ThemePresetSpec(
        id = "CRIMSON_PULSE",
        title = "Crimson Pulse",
        subtitle = "Carbon matte black & ruby rose",
        accentDark = AccentCrimson,
        accentLight = Color(0xFFE11D48),
        glow = Color(0xFFFF859B),
        darkBg = Color(0xFF10070A),
        darkSurface = Color(0xFF1B1014),
        darkElevated = Color(0xFF29181E),
        darkOutgoingBubble = Color(0xFF471625),
        lightOutgoingBubble = Color(0xFFFFE0E7)
    ),
    ThemePresetSpec(
        id = "SOLAR_GOLD",
        title = "Solar Gold",
        subtitle = "Warm onyx black & amber champagne",
        accentDark = AccentGold,
        accentLight = Color(0xFFD97706),
        glow = Color(0xFFFFE082),
        darkBg = Color(0xFF0D0B06),
        darkSurface = Color(0xFF18140C),
        darkElevated = Color(0xFF241E12),
        darkOutgoingBubble = Color(0xFF3E3112),
        lightOutgoingBubble = Color(0xFFFEF0C7)
    )
)

fun resolveThemePresetSpec(themePreset: String, accentPreset: String): ThemePresetSpec {
    val normalized = when {
        themePreset.isNotBlank() -> when (themePreset) {
            "EMERALD" -> "OBSIDIAN_EMERALD"
            "CYAN" -> "MIDNIGHT_SAPPHIRE"
            "VIOLET" -> "ROYAL_AMETHYST"
            "GOLD" -> "SOLAR_GOLD"
            else -> themePreset
        }
        else -> when (accentPreset) {
            "CYAN" -> "MIDNIGHT_SAPPHIRE"
            "VIOLET" -> "ROYAL_AMETHYST"
            "GOLD" -> "SOLAR_GOLD"
            else -> "OBSIDIAN_EMERALD"
        }
    }
    return ChatNovaThemePresets.firstOrNull { it.id == normalized } ?: ChatNovaThemePresets.first()
}

@Immutable
data class ChatNovaColors(
    val isDark: Boolean = true,
    val themePresetId: String = "OBSIDIAN_EMERALD",
    val background: Color = DeepBlack,
    val surface: Color = CharcoalSurface,
    val surfaceElevated: Color = CharcoalElevated,
    val card: Color = CharcoalCard,
    val divider: Color = CharcoalDivider,
    val accent: Color = NeonEmerald,
    val accentSoftGlow: Color = SoftGreenGlow,
    val onAccent: Color = Color(0xFF06160C),
    val textPrimary: Color = TextWhite,
    val textSecondary: Color = TextLightGray,
    val textMuted: Color = TextMutedGray,
    val outgoingBubble: Color = EmeraldBubbleDark,
    val incomingBubble: Color = IncomingBubbleDark,
    val unreadBadgeBg: Color = NeonEmerald,
    val unreadBadgeText: Color = Color(0xFF04140A),
    val tickPending: Color = TickBrownGray,
    val readTick: Color = ReadBlueTick,
    val danger: Color = DangerCoral,
    val warning: Color = WarningAmber
)

val LocalChatNovaColors = staticCompositionLocalOf { ChatNovaColors() }

private val ChatNovaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ChatNovaTheme(
    themeMode: String = "DARK",
    accentPreset: String = "EMERALD",
    themePreset: String = "OBSIDIAN_EMERALD",
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    val preset = resolveThemePresetSpec(themePreset = themePreset, accentPreset = accentPreset)
    val accent = if (useDark) preset.accentDark else preset.accentLight
    val accentGlow = preset.glow

    val novaColors = if (useDark) {
        ChatNovaColors(
            isDark = true,
            themePresetId = preset.id,
            background = preset.darkBg,
            surface = preset.darkSurface,
            surfaceElevated = preset.darkElevated,
            card = preset.darkSurface.copy(alpha = 0.96f),
            divider = Color(0xFF232B27),
            accent = accent,
            accentSoftGlow = accentGlow,
            onAccent = if (preset.id == "CRIMSON_PULSE") Color.White else Color(0xFF06140C),
            textPrimary = TextWhite,
            textSecondary = TextLightGray,
            textMuted = TextMutedGray,
            outgoingBubble = preset.darkOutgoingBubble,
            incomingBubble = preset.darkElevated,
            unreadBadgeBg = accent,
            unreadBadgeText = if (preset.id == "CRIMSON_PULSE") Color.White else Color(0xFF05150B),
            tickPending = TickBrownGray,
            readTick = ReadBlueTick,
            danger = DangerCoral,
            warning = WarningAmber
        )
    } else {
        ChatNovaColors(
            isDark = false,
            themePresetId = preset.id,
            background = LightBg,
            surface = LightSurface,
            surfaceElevated = LightSurfaceAlt,
            card = LightSurface,
            divider = Color(0xFFD5E0DA),
            accent = accent,
            accentSoftGlow = accentGlow,
            onAccent = Color.White,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textMuted = Color(0xFF7B8A82),
            outgoingBubble = preset.lightOutgoingBubble,
            incomingBubble = IncomingBubbleLight,
            unreadBadgeBg = accent,
            unreadBadgeText = Color.White,
            tickPending = Color(0xFF8C7A68),
            readTick = Color(0xFF1D9BF0),
            danger = Color(0xFFD93838),
            warning = Color(0xFFE08B1A)
        )
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = novaColors.accent,
            onPrimary = novaColors.onAccent,
            primaryContainer = novaColors.outgoingBubble,
            onPrimaryContainer = novaColors.accentSoftGlow,
            secondary = novaColors.surfaceElevated,
            onSecondary = novaColors.textPrimary,
            background = novaColors.background,
            onBackground = novaColors.textPrimary,
            surface = novaColors.surface,
            onSurface = novaColors.textPrimary,
            surfaceVariant = novaColors.surfaceElevated,
            onSurfaceVariant = novaColors.textSecondary,
            outline = novaColors.divider,
            error = novaColors.danger,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = novaColors.accent,
            onPrimary = novaColors.onAccent,
            primaryContainer = novaColors.outgoingBubble,
            onPrimaryContainer = LightTextPrimary,
            secondary = novaColors.surfaceElevated,
            onSecondary = novaColors.textPrimary,
            background = novaColors.background,
            onBackground = novaColors.textPrimary,
            surface = novaColors.surface,
            onSurface = novaColors.textPrimary,
            surfaceVariant = novaColors.surfaceElevated,
            onSurfaceVariant = novaColors.textSecondary,
            outline = novaColors.divider,
            error = novaColors.danger,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalChatNovaColors provides novaColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildChatNovaTypography(fontScale),
            shapes = ChatNovaShapes,
            content = content
        )
    }
}
