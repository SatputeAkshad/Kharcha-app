@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.kharcha.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kharcha.app.R

val Ink = Color(0xFF0E0E0F)
val CardBg = Color(0xFF17171A)
val Cream = Color(0xFFF5F1E8)
val Muted = Color(0xFFA8A49A)
val Accent = Color(0xFFFFD23F)
val Expense = Color(0xFFFF8A7A)
val Income = Color(0xFF5BE3A0)
val Line = Color(0xFF26262B)

val Unbounded = FontFamily(
    Font(R.font.unbounded, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.unbounded, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
)
val Mono = FontFamily(
    Font(R.font.space_mono_regular, FontWeight.Normal),
    Font(R.font.space_mono_bold, FontWeight.Bold),
)

@Composable
fun KharchaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent, onPrimary = Ink,
            background = Ink, onBackground = Cream,
            surface = CardBg, onSurface = Cream,
        ),
        content = content,
    )
}

/** Cream border + optional hard offset shadow. Leave room (padding) on the parent for the shadow. */
fun Modifier.nb(bg: Color, shadow: Color? = null, off: Dp = 6.dp, border: Dp = 3.dp): Modifier = this
    .drawBehind { if (shadow != null) drawRect(shadow, Offset(off.toPx(), off.toPx()), size) }
    .background(bg)
    .border(BorderStroke(border, Cream))

@Composable
fun Heading(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Cream) =
    Text(text, modifier, color = color, fontFamily = Unbounded, fontWeight = FontWeight.Black, fontSize = size, lineHeight = size * 1.1f)

@Composable
fun Mono(text: String, size: TextUnit = 14.sp, modifier: Modifier = Modifier, color: Color = Cream, bold: Boolean = false) =
    Text(text, modifier, color = color, fontFamily = Mono, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, fontSize = size)

/** Big yellow button with a hard cream shadow that "presses in". */
@Composable
fun NbButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val o = if (pressed) 5.dp else 0.dp
    Box(modifier.padding(end = 5.dp, bottom = 5.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .offset(o, o)
                .alpha(if (enabled) 1f else 0.4f)
                .nb(Accent, if (pressed) null else Cream, 5.dp)
                .clickable(interactionSource = src, indication = null, enabled = enabled) { onClick() },
            contentAlignment = Alignment.Center,
        ) { Mono(text, 17.sp, color = Ink, bold = true) }
    }
}
