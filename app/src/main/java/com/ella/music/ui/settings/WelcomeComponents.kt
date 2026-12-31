package com.ella.music.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.ella.music.R

internal val Sea = Color(0xFF175F61)
internal val Ink = Color(0xFF1B282B)
internal val Muted = Color(0xFF64716F)
internal val Hairline = Color(0x12203541)

@Composable
internal fun WelcomeText(
    text: String, size: Int, color: Color = Ink, weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier, centered: Boolean = false
) {
    BasicText(text, modifier, style = TextStyle(
        fontSize = size.sp, fontWeight = weight, color = color,
        lineHeight = (size * if (size >= 18) 1.3 else 1.45).sp,
        letterSpacing = (if (size >= 24) -0.85 else if (size >= 16) -0.2 else 0.0).sp,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start
    ))
}

@Composable
internal fun WelcomeIcon(icon: ImageVector, color: Color, size: Dp, description: String? = null) {
    Image(icon, description, Modifier.size(size), colorFilter = ColorFilter.tint(color))
}

@Composable
internal fun WelcomeSleeve(width: Dp) {
    val slide = remember { Animatable(0f) }
    LaunchedEffect(Unit) { slide.animateTo(1f, tween(800, easing = CubicBezierEasing(.22f, .77f, .28f, 1f))) }
    Box(Modifier.width(width).aspectRatio(1.48f).rotate(-7f)) {
        Canvas(Modifier.align(Alignment.CenterEnd).fillMaxHeight(.96f).aspectRatio(1f)
            .graphicsLayer {
                translationX = -.44f * size.width * (1f - slide.value)
                rotationZ = -26f * (1f - slide.value)
            }.shadow(12.dp, CircleShape)) {
            val r = size.width / 2f
            drawCircle(Brush.sweepGradient(listOf(
                Color(0xFF202127), Color(0xFF101114), Color(0xFF41434B), Color(0xFF17181B),
                Color(0xFF666972), Color(0xFF131418), Color(0xFF323336), Color(0xFF131419),
                Color(0xFF676970), Color(0xFF202127)
            )))
            for (i in 23..48) {
                drawCircle(Color(0x80060711), r * i / 50, style = Stroke(r * .006f))
                drawCircle(Color(0x30DBE0F5), r * (i + .36f) / 50, style = Stroke(r * .003f))
            }
            drawCircle(Color(0xFF121417), r * .99f, style = Stroke(.02f * r))
            drawCircle(Color(0xFF141418), .45f * r)
            drawCircle(Color(0xFFE37544), .4f * r)
            drawCircle(Color(0xFFFFE1A7), .25f * r)
            drawCircle(Color(0xFFF3975B), .24f * r)
            drawCircle(Color(0xFFA34924), .125f * r)
            drawCircle(Color(0xFFEB8851), .12f * r)
            drawCircle(Color(0xFFFFF9E3), .02f * r)
            drawCircle(Brush.horizontalGradient(.23f to Color(0xEF0B1216), .65f to Color.Transparent))
        }
        Image(painterResource(R.drawable.welcome_sleeve), null, Modifier.fillMaxHeight().aspectRatio(1f)
            .shadow(16.dp, RoundedCornerShape(3.dp)).border(1.dp, Hairline, RoundedCornerShape(3.dp)))
    }
}

internal enum class WelcomeBadge { Phone, Server, Folder, System }

@Composable
internal fun SourceBadge(badge: WelcomeBadge, side: Dp = 45.dp) {
    val local = badge != WelcomeBadge.Server
    val tint = if (local) Color(0xFFAA562C) else Sea
    Box(Modifier.size(side).background(if (local) Color(0xFFFCE8D7) else Color(0xFFD8EDE9),
        RoundedCornerShape(33)), contentAlignment = Alignment.Center) {
        when (badge) {
            WelcomeBadge.Folder -> WelcomeIcon(Icons.Default.FolderOpen, tint, side * .55f)
            WelcomeBadge.System -> WelcomeIcon(Icons.Default.LibraryMusic, tint, side * .55f)
            else -> Canvas(Modifier.size(side * .56f)) {
                val unit = size.width / 24f
                val stroke = Stroke(1.8f * unit)
                if (local) {
                    drawRoundRect(tint, Offset(5 * unit, unit), Size(14 * unit, 22 * unit),
                        CornerRadius(3 * unit), style = stroke)
                    drawCircle(tint, 2.2f * unit, Offset(10 * unit, 14 * unit))
                    drawLine(tint, Offset(11.5f * unit, 14 * unit), Offset(11.5f * unit, 7 * unit), stroke.width)
                    drawLine(tint, Offset(11.5f * unit, 7 * unit), Offset(15 * unit, 6 * unit), stroke.width)
                    drawLine(tint, Offset(10 * unit, 20 * unit), Offset(14 * unit, 20 * unit), stroke.width)
                } else {
                    for (y in listOf(3f, 14f)) {
                        drawRoundRect(tint, Offset(2 * unit, y * unit), Size(20 * unit, 7 * unit),
                            CornerRadius(2 * unit), style = stroke)
                        drawCircle(tint, unit, Offset(6 * unit, (y + 3.5f) * unit))
                    }
                }
            }
        }
    }
}

@Composable
internal fun SourceCard(
    badge: WelcomeBadge, title: Int, hint: Int, height: Dp = 76.dp,
    selected: Boolean? = null, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(19.dp)
    val active = selected == true
    val action = if (selected == null) Modifier.clickable(role = Role.Button, onClick = onClick)
        else Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
    Row(Modifier.fillMaxWidth().heightIn(min = height).clip(shape)
        .background(if (active) Color(0xFFEFF7F5) else Color.White)
        .border(if (active) 1.6.dp else 1.dp, if (active) Color(0xFF297476) else Hairline, shape)
        .then(action).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        SourceBadge(badge)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WelcomeText(stringResource(title), 16, weight = FontWeight.Bold)
                if (badge == WelcomeBadge.Server) {
                    Spacer(Modifier.width(7.dp))
                    WelcomeText(stringResource(R.string.welcome_optional), 10, Sea, FontWeight.SemiBold,
                        Modifier.background(Color(0xFFE3F3EE), CircleShape).padding(horizontal = 7.dp, vertical = 2.dp))
                }
            }
            WelcomeText(stringResource(hint), 12, Muted)
        }
        when (selected) {
            null -> WelcomeIcon(Icons.Default.ChevronRight, Muted, 20.dp)
            true -> WelcomeIcon(Icons.Default.CheckCircle, Sea, 23.dp)
            false -> Spacer(Modifier.size(20.dp).border(1.5.dp, Color(0xFFC9CECF), CircleShape))
        }
    }
}

@Composable
internal fun WelcomeAction(title: Int, enabled: Boolean = true, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp))
        .background(Sea.copy(alpha = if (enabled) 1f else .45f))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        WelcomeText(stringResource(title), 16, Color.White, FontWeight.SemiBold, centered = true)
        Spacer(Modifier.width(10.dp))
        WelcomeIcon(Icons.AutoMirrored.Filled.ArrowForward, Color.White, 19.dp)
    }
}

@Composable
internal fun WelcomeLink(label: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center) {
        WelcomeText(label, 14, Sea, FontWeight.SemiBold, centered = true)
    }
}
