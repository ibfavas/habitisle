package com.ibfavas.habitisle

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ibfavas.habitisle.resources.*
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun HabitIsleTypography(): Typography {
    val brand = FontFamily(
        Font(Res.font.fraunces_semibold, FontWeight.SemiBold),
        Font(Res.font.fraunces_bold, FontWeight.Bold)
    )
    val ui = FontFamily(
        Font(Res.font.plus_jakarta_sans_regular),
        Font(Res.font.plus_jakarta_sans_medium, FontWeight.Medium),
        Font(Res.font.plus_jakarta_sans_semibold, FontWeight.SemiBold)
    )
    val body = TextStyle(fontFamily = ui, fontSize = 15.sp, fontFeatureSettings = "tnum")
    val title = body.copy(fontFamily = brand, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
    return Typography(
        displayLarge = title, displayMedium = title, displaySmall = title,
        headlineLarge = title, headlineMedium = title, headlineSmall = title,
        titleLarge = title, titleMedium = title, titleSmall = title,
        bodyLarge = body, bodyMedium = body, bodySmall = body,
        labelLarge = body, labelMedium = body, labelSmall = body
    )
}

internal val habitIsleName = buildAnnotatedString {
    withStyle(SpanStyle(color = Ink)) { append("Habit") }
    withStyle(SpanStyle(color = Color(0xff66c184))) { append("Isle") }
}

@Composable
internal fun habitIsleMarkPainter() = painterResource(Res.drawable.habit_isle_mark)

@Composable
internal fun HabitIsleMark(modifier: Modifier = Modifier) {
    Image(habitIsleMarkPainter(), null, modifier)
}

@Composable
internal fun HabitIsleWordmark(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        HabitIsleMark(Modifier.size(43.dp))
        Spacer(Modifier.width(7.dp))
        Text(habitIsleName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 26.sp),
            maxLines = 1)
    }
}
