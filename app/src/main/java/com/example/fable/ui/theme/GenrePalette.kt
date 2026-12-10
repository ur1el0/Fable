package com.example.fable.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

data class GenreSurfaceColors(
    val container: Color,
    val accent: Color,
    val content: Color
)

private val EditorialGenrePalette = listOf(
    GenreSurfaceColors(container = Color(0xFF1F2D27), accent = Color(0xFF2D4339), content = Color(0xFFF4F1EA)), // Forest ink
    GenreSurfaceColors(container = Color(0xFF3A1F28), accent = Color(0xFF522B37), content = Color(0xFFF7EFEA)), // Burgundy cloth
    GenreSurfaceColors(container = Color(0xFF1E2636), accent = Color(0xFF2D3952), content = Color(0xFFF1F5F9)), // Slate binding
    GenreSurfaceColors(container = Color(0xFF3B2B1C), accent = Color(0xFF543D28), content = Color(0xFFF8F1E7)), // Warm umber
    GenreSurfaceColors(container = Color(0xFF2B2438), accent = Color(0xFF3E3452), content = Color(0xFFF3EFF9)), // Deep plum
    GenreSurfaceColors(container = Color(0xFF1B2E36), accent = Color(0xFF27424D), content = Color(0xFFEFF6F8))  // Petrol teal
)

fun genreEditorialSurface(genreName: String): GenreSurfaceColors {
    val index = abs(genreName.trim().lowercase().hashCode()) % EditorialGenrePalette.size
    return EditorialGenrePalette[index]
}
