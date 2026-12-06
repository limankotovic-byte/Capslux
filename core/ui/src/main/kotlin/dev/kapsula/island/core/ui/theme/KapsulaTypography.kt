package dev.kapsula.island.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Типографика из 08 §3: метрики сняты с оригинала, вся гарнитура системная
 * (в оригинале своих шрифтов нет — значит, и нам не нужны).
 */
val KapsulaTypography: Typography =
    Typography(
        // Заголовок экрана («Остров», «Настройки»): 36 sp, W700.
        displaySmall =
            TextStyle(
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = (-0.5).sp,
            ),
        // Значение в раскрытой карточке острова: 30 sp, W700.
        headlineLarge =
            TextStyle(
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.W700,
            ),
        headlineSmall =
            TextStyle(
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.W700,
            ),
        // Заголовок карточки-группы: 17 sp, W600.
        titleMedium =
            TextStyle(
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.W600,
            ),
        titleSmall =
            TextStyle(
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.W600,
            ),
        // Заголовок строки: 16 sp, W600.
        bodyLarge =
            TextStyle(
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.W600,
            ),
        bodyMedium =
            TextStyle(
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.W400,
            ),
        // Подпись строки: 13 sp, W400.
        bodySmall =
            TextStyle(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.W400,
            ),
        labelLarge =
            TextStyle(
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.W600,
            ),
        // Метка раздела: 12 sp, W600, uppercase, tracking +0,1 em.
        labelMedium =
            TextStyle(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.W600,
                letterSpacing = 1.2.sp,
            ),
        // Мелкая подпись в оверлее: 11 sp.
        labelSmall =
            TextStyle(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.W500,
            ),
    )
