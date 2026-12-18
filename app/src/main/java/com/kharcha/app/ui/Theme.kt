@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.kharcha.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kharcha.app.R

// Palette
val Ink = Color(0xFF0E0E0F)
val CardBg = Color(0xFF17171A)
val Cream = Color(0xFFF5F1E8)
val Muted = Color(0xFFB4B0A5)
val Accent = Color(0xFFFFD23F)
val Expense = Color(0xFFFF8A7A)
val Income = Color(0xFF5BE3A0)
val Line = Color(0xFF2A2A2F)

/** One type scale for the whole app. Nothing smaller than 12sp. */
object Type {
    val display = 40.sp   // the balance
    val title = 26.sp     // screen titles
    val section = 16.sp   // section headings
    val body = 15.sp      // rows, labels
    val small = 13.sp     // captions, helper text
    val chip = 12.sp      // category chips (4 across)
}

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

/** A tap target that TalkBack announces as a button. */
fun Modifier.tap(onClick: () -> Unit): Modifier = this.clickable(role = Role.Button, onClick = onClick)

@Composable
fun Heading(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Cream) =
    Text(text, modifier, color = color, fontFamily = Unbounded, fontWeight = FontWeight.Black, fontSize = size, lineHeight = size * 1.1f)

@Composable
fun Mono(
    text: String,
    size: TextUnit = Type.body,
    modifier: Modifier = Modifier,
    color: Color = Cream,
    bold: Boolean = false,
    underline: Boolean = false,
) = Text(
    text, modifier, color = color, fontFamily = Mono,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, fontSize = size,
    textDecoration = if (underline) TextDecoration.Underline else null,
)

/** A text link: accent colour, bold, underlined, 48dp tall to tap. */
@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: TextUnit = Type.body) {
    Box(modifier.heightIn(min = 48.dp).tap(onClick).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        Mono(text, size, color = Accent, bold = true, underline = true)
    }
}

/** A drawn ✕ (Space Mono has no such glyph, so it is drawn instead of typed). */
@Composable
fun CrossIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(14.dp)) {
        val w = 2.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), w, StrokeCap.Square)
        drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Square)
    }
}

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
                .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button) { onClick() },
            contentAlignment = Alignment.Center,
        ) { Mono(text, 17.sp, color = Ink, bold = true) }
    }
}

/** Keypad key: flips to the accent colour while pressed so each tap is felt. */
@Composable
fun NbKey(label: String, modifier: Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    Box(
        modifier.height(56.dp).nb(if (down) Accent else CardBg, null, border = 2.dp)
            .clickable(interactionSource = src, indication = null, role = Role.Button) { onClick() },
        contentAlignment = Alignment.Center,
    ) { Mono(label, if (label == "Del") 16.sp else 22.sp, color = if (down) Ink else Cream, bold = true) }
}
