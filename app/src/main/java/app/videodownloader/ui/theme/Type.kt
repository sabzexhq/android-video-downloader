package app.videodownloader.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.videodownloader.R

/**
 * Vazirmatn variable font (SIL OFL), bundled in res/font/vazirmatn.ttf.
 * Falls back to the system font if the file is ever removed.
 */
val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn, FontWeight.Normal),
    Font(R.font.vazirmatn, FontWeight.Medium),
    Font(R.font.vazirmatn, FontWeight.Bold)
)
