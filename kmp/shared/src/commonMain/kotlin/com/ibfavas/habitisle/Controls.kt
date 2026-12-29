package com.ibfavas.habitisle

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val radius = RoundedCornerShape(16.dp)
internal val OnMoss = Color(0xff0b150e)

@Composable
internal fun Label(text: String, size: Int = 15, color: Color = Ink, weight: FontWeight = FontWeight.Normal,
                   modifier: Modifier = Modifier, serif: Boolean = false, lines: Int = Int.MAX_VALUE) {
    Text(text, modifier, color, maxLines = lines, overflow = TextOverflow.Ellipsis, style = TextStyle(
        fontFamily = (if (serif) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium).fontFamily,
        fontWeight = if (serif && weight < FontWeight.SemiBold) FontWeight.SemiBold else weight, fontSize = size.sp, lineHeight = (size * 1.32f).sp, fontFeatureSettings = "tnum"
    ))
}

internal enum class Icon(val description: String) {
    Insights("Insights"), Share("Share"), More("More"), Down("Goals"), Close("Close"), Reset("Reset view"),
    Plus("New goal"), Atlas("World atlas"), Settings("Settings"), Back("Previous"), Next("Next"),
    Leaf("Thriving"), Sprout("Partial"), Moon("Rest"), Rain("Missed"), Tick("Selected"), Edit("Edit note")
}

@Composable
internal fun Glyph(icon: Icon, color: Color = Ink, size: Int = 22) {
    val path = remember { Path() }
    Canvas(Modifier.size(size.dp)) {
        scale(this.size.width / 24, pivot = Offset.Zero) {
            val stroke = Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun line(a: Int, b: Int, c: Int, d: Int, width: Float = 1.75f) =
                drawLine(color, Offset(a.toFloat(),b.toFloat()), Offset(c.toFloat(),d.toFloat()),width, StrokeCap.Round)
            fun circle(x: Int, y: Int, r: Float) =
                drawCircle(color,r,Offset(x.toFloat(),y.toFloat()),style=stroke)
            fun curve(block: Path.() -> Unit) {
                path.rewind()
                path.block()
                drawPath(path,color,style=stroke)
            }
            when (icon) {
                Icon.Insights -> { line(5,19,5,12,2.6f); line(12,19,12,5,2.6f); line(19,19,19,9,2.6f) }
                Icon.Share -> {
                    circle(5,12,2.6f); circle(18,5,2.6f); circle(18,19,2.6f)
                    line(8,11,15,7); line(8,13,15,17)
                }
                Icon.More -> for (x in 5..19 step 7) drawCircle(color,1.75f,Offset(x.toFloat(),12f))
                Icon.Down -> { line(6,9,12,15); line(12,15,18,9) }
                Icon.Close -> { line(6,6,18,18); line(6,18,18,6) }
                Icon.Plus -> { line(5,12,19,12); line(12,5,12,19) }
                Icon.Reset -> {
                    circle(12,12,7.5f); circle(12,12,2f)
                    line(12,2,12,5); line(12,19,12,22); line(2,12,5,12); line(19,12,22,12)
                }
                Icon.Atlas -> {
                    curve {
                        moveTo(3f,5f); lineTo(9f,3f); lineTo(15f,6f); lineTo(21f,4f)
                        lineTo(21f,19f); lineTo(15f,21f); lineTo(9f,18f); lineTo(3f,20f); close()
                    }
                    line(9,3,9,18); line(15,6,15,21)
                }
                Icon.Settings -> {
                    line(3,7,6,7); circle(9,7,3f); line(12,7,21,7)
                    line(3,17,12,17); circle(15,17,3f); line(18,17,21,17)
                }
                Icon.Next -> { line(9,6,15,12); line(15,12,9,18) }
                Icon.Back -> { line(15,6,9,12); line(9,12,15,18) }
                Icon.Tick -> { line(4,12,10,18); line(10,18,20,6) }
                Icon.Leaf -> {
                    curve {
                        moveTo(5f,18f); cubicTo(0f,4f,15f,7f,20f,3f)
                        cubicTo(22f,18f,13f,22f,5f,18f)
                    }
                    line(3,21,15,10)
                }
                Icon.Sprout -> {
                    line(12,21,12,13)
                    curve {
                        moveTo(12f,16f); quadraticTo(2f,15f,3f,7f); quadraticTo(12f,7f,12f,16f)
                        moveTo(12f,13f); quadraticTo(12f,3f,21f,4f); quadraticTo(21f,13f,12f,13f)
                    }
                }
                Icon.Moon -> curve {
                    moveTo(20f,15f); cubicTo(12f,17f,6f,10f,10f,3f)
                    cubicTo(-2f,6f,3f,24f,15f,20f); quadraticTo(19f,19f,20f,15f)
                }
                Icon.Rain -> {
                    curve {
                        moveTo(6f,14f); cubicTo(-1f,12f,3f,5f,8f,7f)
                        cubicTo(10f,1f,18f,3f,18f,8f); cubicTo(23f,8f,23f,15f,18f,14f)
                    }
                    line(9,14,7,19); line(15,14,13,20)
                }
                Icon.Edit -> curve {
                    moveTo(4f,20f); lineTo(5f,15f); lineTo(17f,3f); lineTo(21f,7f)
                    lineTo(9f,19f); close()
                }
            }
        }
    }
}

@Composable
internal fun Tool(icon: Icon, modifier: Modifier = Modifier, color: Color = Ink, action: () -> Unit) {
    Box(modifier.size(48.dp).clip(radius).clickable(role = Role.Button, onClick = action)
        .semantics { contentDescription = icon.description }, Alignment.Center) { Glyph(icon, color) }
}

@Composable
internal fun Action(text: String, modifier: Modifier = Modifier, primary: Boolean = false,
                    enabled: Boolean = true, action: () -> Unit) {
    val bg = if (primary && enabled) Moss else Raised
    val fg = when { !enabled -> Stone; primary -> OnMoss; else -> Ink }
    Box(modifier.fillMaxWidth().heightIn(min = 52.dp).clip(radius).background(bg)
        .clickable(enabled, role = Role.Button, onClick = action).padding(12.dp), Alignment.Center) {
        Label(text, 16, fg, FontWeight.SemiBold)
    }
}

@Composable
internal fun Field(value: String, hint: String, limit: Int, modifier: Modifier = Modifier, onValue: (String) -> Unit) {
    BasicTextField(value, { onValue(it.singleLine().take(limit)) }, modifier.fillMaxWidth().clip(radius)
        .background(Raised).padding(16.dp).semantics { contentDescription = hint },
        singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink, fontSize = 16.sp, fontFeatureSettings = "tnum"),
        cursorBrush = SolidColor(Moss), decorationBox = { inner ->
            Box { if (value.isEmpty()) Label(hint,16,Stone); inner() }
        })
}

@Composable
internal fun StatusDock(selected: Status?, choose: (Status) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        statuses.forEach { status ->
            val active = selected == status
            val color = status.color
            val icon = when (status) {
                Status.Thriving -> Icon.Leaf
                Status.Partial -> Icon.Sprout
                Status.Rest -> Icon.Moon
                else -> Icon.Rain
            }
            Column(Modifier.weight(1f).clip(radius)
                .background(if (active) color.copy(alpha = .22f) else Raised.copy(alpha = .62f))
                .clickable(role = Role.Button) { choose(status) }.semantics { this.selected = active }
                .padding(vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Glyph(icon, color, 23)
                Spacer(Modifier.height(7.dp))
                Label(status.name, 13, if (active) color else Ink, FontWeight.Medium)
            }
        }
    }
}

@Composable
internal fun MenuRow(title: String, icon: Icon? = null, detail: String? = null,
                     selected: Boolean = false, enabled: Boolean = true, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(radius).clickable(enabled, onClick = action)
        .padding(vertical = 9.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (icon != null) Glyph(icon, Stone)
        Column(Modifier.weight(1f)) {
            Label(title, 16, if (enabled) Ink else Stone, FontWeight.Medium)
            if (detail != null) Label(detail,13,Stone)
        }
        if (selected) Glyph(Icon.Tick,Moss) else if (enabled) Glyph(Icon.Next,Stone,17)
    }
}
