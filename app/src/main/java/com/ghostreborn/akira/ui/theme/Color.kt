package com.ghostreborn.akira.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Akira Solo Leveling inspired Primary Palette
val AkiraPrimary = Color(0xFF7C3AED)
val AkiraPrimaryLight = Color(0xFF8B5CF6)
val AkiraPrimaryDark = Color(0xFF6D28D9)
val AkiraAccentSubtle = Color(0xFFF3E8FF)

// Akira 3-Color Signature Logo & Button Gradient Colors
val AkiraLogoBlue = Color(0xFF3B82F6)
val AkiraLogoPurple = Color(0xFF8B5CF6)
val AkiraLogoPink = Color(0xFFEC4899)

// Light Mode Surfaces & Backgrounds
val AkiraBackground = Color(0xFFFAF9FE)
val AkiraBackgroundGradientStart = Color(0xFFFFFFFF)
val AkiraBackgroundGradientEnd = Color(0xFFF4EDFF)
val AkiraSurface = Color(0xFFFFFFFF)
val AkiraSurfaceUnfocused = Color(0xFFF8FAFC)
val AkiraSurfaceBorder = Color(0xFFE2E8F0)
val AkiraSurfaceBorderFocused = Color(0xFF7C3AED)

// Dark Mode Surfaces & Backgrounds
val AkiraDarkBackground = Color(0xFF0F0F14)
val AkiraDarkSurface = Color(0xFF171720)
val AkiraDarkSurfaceUnfocused = Color(0xFF1C1C28)
val AkiraDarkSurfaceBorder = Color(0xFF2A2A3D)
val AkiraDarkSurfaceBorderFocused = Color(0xFF8B5CF6)

// Text & Icon Colors
val AkiraTextPrimary = Color(0xFF1E1B2E)
val AkiraTextSecondary = Color(0xFF6E6B7B)
val AkiraTextHint = Color(0xFF94A3B8)
val AkiraDarkTextPrimary = Color(0xFFF1F0F7)
val AkiraDarkTextSecondary = Color(0xFFA09CB0)

// Ambient Glows
val AkiraAmbientGlow = Color(0x1A8B5CF6)
val AkiraFocusGlow = Color(0x267C3AED)

// Brushes
val AkiraLogoGradientBrush = Brush.horizontalGradient(
    colors = listOf(AkiraLogoBlue, AkiraLogoPurple, AkiraLogoPink)
)

val AkiraPrimaryGradientBrush = Brush.horizontalGradient(
    colors = listOf(AkiraPrimaryLight, AkiraPrimaryDark)
)
