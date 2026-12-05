package io.github.camalzadeh.waggle.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.camalzadeh.waggle.ui.theme.HiveColors

/** The bees of Waggle; each one has a job in the app. */
enum class BeeRole {
    /** Keeps the dashboard alive. */
    Worker,

    /** Flies out to run a read-only tool and brings the result back. */
    Forager,

    /** Guard Bee: checks everything at the hive entrance. */
    Guard,

    /** A robber bee: an injected instruction trying to sneak in. */
    Robber,

    /** The queen: the beekeeper's own server, or the app icon. */
    Queen,
}

/**
 * A small vector bee with flapping wings and a gentle hover.
 *
 * Drawn on a 32 x 32 design grid so it stays crisp at any [size].
 */
@Composable
fun Bee(
    role: BeeRole,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    flapping: Boolean = true,
    facingRight: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "bee")
    val flap by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (role == BeeRole.Robber) 70 else 95, easing = LinearEasing), RepeatMode.Reverse),
        label = "flap",
    )
    val bob by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob",
    )
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 32f
        scale(if (facingRight) 1f else -1f, 1f) {
            translate(top = if (flapping) bob * u * 0.9f else 0f) {
                drawBee(role, u, if (flapping) flap else 0.35f)
            }
        }
    }
}

private data class BeeLook(
    val body: Color,
    val bodyShade: Color,
    val stripe: Color,
    val head: Color,
    val eye: Color,
)

private fun lookOf(role: BeeRole): BeeLook = when (role) {
    BeeRole.Robber -> BeeLook(Color(0xFF5A3C3C), Color(0xFF2A1C1C), HiveColors.Sting, Color(0xFF3A2424), Color(0xFFFF6B6B))
    BeeRole.Queen -> BeeLook(Color(0xFFF7A53A), Color(0xFFC9761A), HiveColors.Stripe, Color(0xFF3D2A18), Color.White)
    else -> BeeLook(HiveColors.Pollen, HiveColors.HoneyDeep, HiveColors.Stripe, Color(0xFF3D2A18), Color.White)
}

/** Draws a bee facing right into a 32u x 32u box. [flap] is the wing phase 0..1. */
internal fun DrawScope.drawBee(role: BeeRole, u: Float, flap: Float) {
    val look = lookOf(role)
    val queen = role == BeeRole.Queen
    val bodyCenter = Offset(14.5f * u, 18.5f * u)
    val bodyRx = (if (queen) 10.5f else 8.6f) * u
    val bodyRy = (if (queen) 5.6f else 6.4f) * u
    val headCenter = Offset(bodyCenter.x + bodyRx + 2.6f * u, 16.8f * u)
    val headR = 4.6f * u
    val outline = Color(0xFF1A1008).copy(alpha = 0.85f)

    // Legs.
    for (i in 0..2) {
        val x = bodyCenter.x - 3.5f * u + i * 3.6f * u
        drawLine(outline, Offset(x, bodyCenter.y + bodyRy * 0.7f), Offset(x - 1.2f * u, bodyCenter.y + bodyRy + 2.4f * u), strokeWidth = 1.1f * u, cap = StrokeCap.Round)
    }
    if (role == BeeRole.Forager) {
        drawCircle(HiveColors.Nectar, 2.2f * u, Offset(bodyCenter.x - 1.6f * u, bodyCenter.y + bodyRy + 2.2f * u))
        drawCircle(HiveColors.Pollen, 1.9f * u, Offset(bodyCenter.x + 2.6f * u, bodyCenter.y + bodyRy + 2.6f * u))
        drawCircle(Color.White.copy(alpha = 0.5f), 0.6f * u, Offset(bodyCenter.x - 2.2f * u, bodyCenter.y + bodyRy + 1.5f * u))
    }

    // Back wing.
    drawWing(Offset(bodyCenter.x + 1.5f * u, bodyCenter.y - bodyRy * 0.7f), u, flap, back = true, robber = role == BeeRole.Robber)

    // Stinger.
    val sting = Path().apply {
        moveTo(bodyCenter.x - bodyRx + 0.8f * u, bodyCenter.y - 1.3f * u)
        lineTo(bodyCenter.x - bodyRx - 3.2f * u, bodyCenter.y + 0.6f * u)
        lineTo(bodyCenter.x - bodyRx + 0.8f * u, bodyCenter.y + 1.6f * u)
        close()
    }
    drawPath(sting, outline)

    // Body with stripes.
    val bodyRect = Rect(bodyCenter.x - bodyRx, bodyCenter.y - bodyRy, bodyCenter.x + bodyRx, bodyCenter.y + bodyRy)
    val body = Path().apply { addOval(bodyRect) }
    drawPath(body, Brush.verticalGradient(listOf(lerpColor(look.body, Color.White, 0.25f), look.body, look.bodyShade), startY = bodyRect.top, endY = bodyRect.bottom))
    clipPath(body) {
        val stripeWidth = 2.5f * u
        val starts = if (queen) listOf(-5.5f, -0.5f, 4.5f) else listOf(-4.2f, 1.2f)
        starts.forEach { dx ->
            drawRect(look.stripe, Offset(bodyCenter.x + dx * u, bodyRect.top), Size(stripeWidth, bodyRect.height))
        }
        drawRect(look.stripe, Offset(bodyRect.left, bodyRect.top), Size(2.2f * u, bodyRect.height))
        // Fuzz highlight.
        drawOval(Color.White.copy(alpha = 0.22f), Offset(bodyCenter.x - bodyRx * 0.6f, bodyRect.top + 1.1f * u), Size(bodyRx * 1.1f, bodyRy * 0.55f))
    }
    drawPath(body, outline, style = Stroke(0.9f * u))
    drawPath(body, HiveColors.Wax.copy(alpha = 0.18f), style = Stroke(0.4f * u))

    // Head.
    drawCircle(look.head, headR, headCenter)
    drawCircle(HiveColors.Honey.copy(alpha = 0.35f), headR, headCenter, style = Stroke(0.6f * u))
    drawCircle(Color.White.copy(alpha = 0.12f), headR * 0.55f, headCenter + Offset(-1.2f * u, -1.5f * u))
    // Antennae.
    for ((dx, len) in listOf(0.4f to 1f, 2.4f to 0.85f)) {
        val root = headCenter + Offset(dx * u - 0.8f * u, -headR * 0.8f)
        val tip = root + Offset(2.6f * u * len, -4.6f * u * len)
        val antenna = Path().apply {
            moveTo(root.x, root.y)
            quadraticTo(root.x + 0.2f * u, tip.y + 1.5f * u, tip.x, tip.y)
        }
        drawPath(antenna, look.head, style = Stroke(0.9f * u, cap = StrokeCap.Round))
        drawCircle(look.head, 1.1f * u, tip)
    }
    // Eye.
    val eyeCenter = headCenter + Offset(1.6f * u, -0.6f * u)
    drawCircle(look.eye, 1.7f * u, eyeCenter)
    drawCircle(Color(0xFF120A04), 0.95f * u, eyeCenter + Offset(0.45f * u, 0.15f * u))
    drawCircle(Color.White, 0.35f * u, eyeCenter + Offset(0.2f * u, -0.45f * u))
    if (role == BeeRole.Robber) {
        drawLine(HiveColors.Sting, eyeCenter + Offset(-2f * u, -2.6f * u), eyeCenter + Offset(1.9f * u, -1.2f * u), strokeWidth = 1.1f * u, cap = StrokeCap.Round)
    } else {
        // Smile.
        val smile = Path().apply {
            moveTo(headCenter.x + 1.4f * u, headCenter.y + 2.1f * u)
            quadraticTo(headCenter.x + 2.7f * u, headCenter.y + 3f * u, headCenter.x + 3.6f * u, headCenter.y + 1.6f * u)
        }
        drawPath(smile, Color.White.copy(alpha = 0.8f), style = Stroke(0.6f * u, cap = StrokeCap.Round))
    }

    when (role) {
        BeeRole.Guard -> drawGuardGear(headCenter, headR, bodyCenter, bodyRx, u)
        BeeRole.Queen -> drawCrown(headCenter, headR, u)
        else -> Unit
    }

    // Front wing on top.
    drawWing(Offset(bodyCenter.x - 0.5f * u, bodyCenter.y - bodyRy * 0.75f), u, flap, back = false, robber = role == BeeRole.Robber)
}

private fun DrawScope.drawWing(root: Offset, u: Float, flap: Float, back: Boolean, robber: Boolean) {
    // Wings sweep back over the body; the flap swings them between raised and lowered.
    val angle = (if (back) -42f else -58f) + flap * 40f
    rotate(degrees = angle, pivot = root) {
        val rect = Rect(root.x - 2.6f * u, root.y - 8.2f * u, root.x + 2.6f * u, root.y + 0.3f * u)
        val tint = if (robber) Color(0xFFFFB3B3) else Color(0xFFCFEAFF)
        drawOval(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (back) 0.35f else 0.55f), tint.copy(alpha = if (back) 0.18f else 0.28f)),
                startY = rect.top,
                endY = rect.bottom,
            ),
            rect.topLeft,
            rect.size,
        )
        drawOval(Color.White.copy(alpha = if (back) 0.35f else 0.6f), rect.topLeft, rect.size, style = Stroke(0.5f * u))
        drawLine(Color.White.copy(alpha = 0.35f), Offset(rect.center.x, rect.bottom - 0.8f * u), Offset(rect.center.x - 0.5f * u, rect.top + 1.8f * u), strokeWidth = 0.35f * u)
    }
}

private fun DrawScope.drawGuardGear(headCenter: Offset, headR: Float, bodyCenter: Offset, bodyRx: Float, u: Float) {
    // Helmet: a purple cap that sits above the eye.
    val rim = headCenter.y - headR * 0.42f
    val helmet = Path().apply {
        arcTo(Rect(headCenter.x - headR * 1.04f, headCenter.y - headR * 1.2f, headCenter.x + headR * 1.04f, headCenter.y + headR * 0.36f), 180f, 180f, true)
        close()
    }
    drawPath(helmet, Brush.verticalGradient(listOf(Color(0xFFC2ABFF), HiveColors.Royal), startY = headCenter.y - headR * 1.2f, endY = rim))
    drawLine(HiveColors.Wax, Offset(headCenter.x - headR * 1.12f, rim), Offset(headCenter.x + headR * 1.12f, rim), strokeWidth = 0.9f * u, cap = StrokeCap.Round)
    drawCircle(HiveColors.Honey, 0.7f * u, Offset(headCenter.x, headCenter.y - headR * 1.05f))
    // Hexagonal shield held in front.
    val shieldCenter = Offset(bodyCenter.x + bodyRx * 0.55f, bodyCenter.y + 2.6f * u)
    val shield = hexagonAt(shieldCenter, 4.1f * u, pointyTop = true, cornerRadius = 0.7f * u)
    drawPath(shield, Brush.verticalGradient(listOf(Color(0xFF9F80FF), Color(0xFF5B34D6)), startY = shieldCenter.y - 4f * u, endY = shieldCenter.y + 4f * u))
    drawPath(shield, HiveColors.Honey, style = Stroke(0.9f * u, join = StrokeJoin.Round))
    drawPath(hexagonAt(shieldCenter, 1.7f * u, pointyTop = true), HiveColors.Honey)
}

private fun DrawScope.drawCrown(headCenter: Offset, headR: Float, u: Float) {
    val base = headCenter.y - headR * 0.75f
    val crown = Path().apply {
        moveTo(headCenter.x - 3.2f * u, base)
        lineTo(headCenter.x - 3.6f * u, base - 3.6f * u)
        lineTo(headCenter.x - 1.6f * u, base - 1.8f * u)
        lineTo(headCenter.x, base - 4.4f * u)
        lineTo(headCenter.x + 1.6f * u, base - 1.8f * u)
        lineTo(headCenter.x + 3.6f * u, base - 3.6f * u)
        lineTo(headCenter.x + 3.2f * u, base)
        close()
    }
    drawPath(crown, Brush.verticalGradient(listOf(Color(0xFFFFE680), HiveColors.HoneyDeep), startY = base - 4.4f * u, endY = base))
    drawPath(crown, Color(0xFF7A4A00), style = Stroke(0.5f * u, join = StrokeJoin.Round))
    drawCircle(HiveColors.Royal, 0.8f * u, Offset(headCenter.x, base - 1.4f * u))
}

internal fun lerpColor(a: Color, b: Color, t: Float): Color = androidx.compose.ui.graphics.lerp(a, b, t)
