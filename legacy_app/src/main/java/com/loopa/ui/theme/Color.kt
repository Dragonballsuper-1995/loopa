package com.loopa.ui.theme

import androidx.compose.ui.graphics.Color

// ── Loopa Lumen OS "Slab" Design System Tokens ───────────────────────────────
// Canvas / Background layers
val SlabInk       = Color(0xFF141414)   // Solid ink ground & continuous 2px outlines
val SlabPaper     = Color(0xFFF3F0E8)   // Warm paper ground & high-contrast slabs
val SlabOrange    = Color(0xFFFF6A2B)   // High-voltage orange primary accent
val SlabLime      = Color(0xFFDFFF5E)   // Electric lime contrast accent
val SlabLilac     = Color(0xFFC8B8FF)   // Geometric lilac accent
val SlabSky       = Color(0xFF7FD4FF)   // Crisp sky blue accent
val SlabMutedInk  = Color(0xFFC9C5BC)   // Muted text on ink

// Mapped Loop tokens for system-wide compatibility
val LoopBase    = SlabInk               // Pure #141414 ink background
val LoopSurface = Color(0xFF1F1F24)     // Secondary dark slab
val LoopRaised  = Color(0xFF28282E)     // Elevated ink tile
val LoopAmber       = SlabOrange        // #FF6A2B
val LoopAmberStrong = Color(0xFFE05316) // Active / pressed states
val LoopAmberSubtle = Color(0xFF331B10) // Chip / tag background tint

// Secondary Accents & Badges
val LoopTerracotta  = SlabLilac         // Lilac secondary accent
val LoopGold        = Color(0xFFFFD700) // Star rating
val LoopCyan        = SlabSky           // #7FD4FF
val LoopPurple      = SlabLilac         // #C8B8FF

// Foreground / Typography
val TextPrimary   = SlabPaper           // High-contrast paper white (#F3F0E8)
val TextSecondary = SlabMutedInk        // #C9C5BC
val TextMuted     = Color(0xFF8E8A82)   // Accessible meta text

// Semantic
val LoopSuccess = SlabLime              // Watched state (#DFFF5E)
val LoopError   = Color(0xFFFF4D4D)     // Error / remove state

// Borders — Solid continuous Slab strokes, 0% opacity tricks
val BorderSubtle  = Color(0x33F3F0E8)   // Hairline dividers
val BorderDefault = SlabInk             // Solid 2px ink border
val BorderStrong  = SlabPaper           // High-visibility focus/active stroke

// ── Material You Mappings (Dark Theme) ───────────────────────────────────────
val md_theme_dark_primary             = LoopAmber
val md_theme_dark_onPrimary           = LoopBase
val md_theme_dark_primaryContainer    = LoopAmberSubtle
val md_theme_dark_onPrimaryContainer  = LoopAmber
val md_theme_dark_secondary           = LoopSurface
val md_theme_dark_onSecondary         = TextPrimary
val md_theme_dark_secondaryContainer  = LoopRaised
val md_theme_dark_onSecondaryContainer = TextSecondary
val md_theme_dark_tertiary            = TextSecondary
val md_theme_dark_onTertiary          = LoopBase
val md_theme_dark_tertiaryContainer   = LoopRaised
val md_theme_dark_onTertiaryContainer = TextPrimary
val md_theme_dark_error               = LoopError
val md_theme_dark_onError             = LoopBase
val md_theme_dark_errorContainer      = Color(0xFF3B1515)
val md_theme_dark_onErrorContainer    = LoopError
val md_theme_dark_outline             = BorderSubtle
val md_theme_dark_background          = LoopBase
val md_theme_dark_onBackground        = TextPrimary
val md_theme_dark_surface             = LoopSurface
val md_theme_dark_onSurface           = TextPrimary
val md_theme_dark_surfaceVariant      = LoopRaised
val md_theme_dark_onSurfaceVariant    = TextSecondary
val md_theme_dark_inverseSurface      = TextPrimary
val md_theme_dark_inverseOnSurface    = LoopBase
val md_theme_dark_inversePrimary      = LoopAmberStrong
val md_theme_dark_surfaceTint         = LoopAmber
val md_theme_dark_outlineVariant      = BorderSubtle
val md_theme_dark_scrim               = Color(0xCC060608)
