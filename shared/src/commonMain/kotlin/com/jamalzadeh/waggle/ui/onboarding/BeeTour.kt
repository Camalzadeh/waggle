@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.jamalzadeh.waggle.ui.onboarding

import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.theme.HiveColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** One stop of the tour: what to point at, and what Scout says there. */
data class TourStep(val targetId: String?, val title: String, val text: String)

/** Where each tour target sits on screen, filled in by [tourTarget]. */
class TourTargets {
    internal val bounds = mutableStateMapOf<String, Rect>()
    internal val hexagons = mutableStateMapOf<String, Boolean>()
}

val LocalTourTargets = staticCompositionLocalOf { TourTargets() }

/** Marks a piece of UI so Scout can fly to it and light it up; [hexagon] shapes the spotlight like a comb cell. */
fun Modifier.tourTarget(id: String, hexagon: Boolean = false): Modifier = composed {
    val targets = LocalTourTargets.current
    onGloballyPositioned {
        targets.bounds[id] = it.boundsInRoot()
        targets.hexagons[id] = hexagon
    }
}

/**
 * Scout's guided tour, in the spirit of a game tutorial: the screen dims, a spotlight opens
 * on the part being explained, and Scout flies over with a speech bubble.
 */
@Composable
fun BeeTour(steps: List<TourStep>, onDone: () -> Unit, modifier: Modifier = Modifier, onFinish: () -> Unit = onDone) {
    if (steps.isEmpty()) return
    val targets = LocalTourTargets.current
    var index by remember { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val step = steps[index]
    val last = index == steps.lastIndex
    val next: () -> Unit = { if (last) onFinish() else index++ }
    // The system back button skips the tour instead of leaving the app.
    BackHandler { onDone() }

    BoxWithConstraints(
        modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            .pointerInput(index) { detectTapGestures { next() } },
    ) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val pad = with(density) { 10.dp.toPx() }
        val target = step.targetId?.let { targets.bounds[it] }?.translate(-origin)?.inflate(pad)
        val hexagon = step.targetId?.let { targets.hexagons[it] } == true

        // The spotlight glides between targets instead of jumping.
        val hole = target ?: Rect(Offset(width / 2, height / 2), Size.Zero)
        val spring = spring<Float>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)
        val left by animateFloatAsState(hole.left, spring, label = "left")
        val top by animateFloatAsState(hole.top, spring, label = "top")
        val right by animateFloatAsState(hole.right, spring, label = "right")
        val bottom by animateFloatAsState(hole.bottom, spring, label = "bottom")
        val pulse by rememberInfiniteTransition(label = "tour").animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
            label = "pulse",
        )

        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            drawRect(Color(0xE6120C04))
            if (right - left > 1f) {
                val grow = 14.dp.toPx() * pulse
                val ring = HiveColors.Honey.copy(alpha = 0.9f * (1f - pulse))
                if (hexagon) {
                    drawPath(hexPath(left, top, right, bottom), Color.Black, blendMode = BlendMode.Clear)
                    drawPath(hexPath(left - grow, top - grow, right + grow, bottom + grow), ring, style = Stroke(3.dp.toPx()))
                    drawPath(hexPath(left, top, right, bottom), HiveColors.Honey, style = Stroke(2.5f.dp.toPx()))
                } else {
                    val corner = CornerRadius(18.dp.toPx())
                    drawRoundRect(Color.Black, Offset(left, top), Size(right - left, bottom - top), corner, blendMode = BlendMode.Clear)
                    drawRoundRect(
                        ring,
                        Offset(left - grow, top - grow),
                        Size(right - left + grow * 2, bottom - top + grow * 2),
                        CornerRadius(corner.x + grow),
                        style = Stroke(3.dp.toPx()),
                    )
                    drawRoundRect(HiveColors.Honey, Offset(left, top), Size(right - left, bottom - top), corner, style = Stroke(2.dp.toPx()))
                }
            }
        }

        // The bubble sits below a target in the top half of the screen and above one in the bottom half.
        val bubbleWidth = minOf(maxWidth - 32.dp, 380.dp)
        val bubbleWidthPx = with(density) { bubbleWidth.toPx() }
        val margin = with(density) { 16.dp.toPx() }
        val estimatedBubbleHeight = with(density) { 230.dp.toPx() }
        val bubbleX = ((target?.center?.x ?: (width / 2)) - bubbleWidthPx / 2).coerceIn(margin, width - bubbleWidthPx - margin)
        val bubbleY = when {
            target == null -> height / 2 - estimatedBubbleHeight / 2
            target.center.y < height / 2 -> (target.bottom + margin * 2.5f).coerceAtMost(height - estimatedBubbleHeight - margin)
            else -> (target.top - estimatedBubbleHeight - margin).coerceAtLeast(margin * 3)
        }
        val bubble by animateOffsetAsState(Offset(bubbleX, bubbleY), spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow), label = "bubble")

        // Scout flies in from off screen, then follows the bubble and hovers in a figure of eight.
        // On the welcome step Scout is bigger and sits on top of the bubble, centred.
        val scoutSize = if (target == null) 96.dp else 64.dp
        val scoutPx = with(density) { scoutSize.toPx() }
        val scoutTarget = if (target == null) {
            Offset(width / 2 - scoutPx / 2, bubbleY - scoutPx * 0.85f)
        } else {
            Offset(
                (bubbleX + bubbleWidthPx - scoutPx * 0.75f).coerceAtMost(width - scoutPx - margin / 2),
                bubbleY - scoutPx * 0.7f,
            )
        }
        val scoutMotion = remember { Animatable(Offset(-scoutPx * 2, height * 0.25f), Offset.VectorConverter) }
        LaunchedEffect(scoutTarget) {
            scoutMotion.animateTo(scoutTarget, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessVeryLow))
        }
        val scout = scoutMotion.value
        val hover by rememberInfiniteTransition(label = "hover").animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(2600, easing = androidx.compose.animation.core.LinearEasing)),
            label = "hover",
        )
        val hoverX = sin(hover * 2 * PI).toFloat() * with(density) { 6.dp.toPx() }
        val hoverY = sin(hover * 4 * PI).toFloat() * with(density) { 4.dp.toPx() }

        Column(
            Modifier
                .offset { IntOffset(bubble.x.roundToInt(), bubble.y.roundToInt()) }
                .width(bubbleWidth)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(2.dp, HiveColors.Honey.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                // Taps on the bubble itself should not skip ahead.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedContent(step, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "step") { shown ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Scout", style = MaterialTheme.typography.labelMedium, color = HiveColors.Honey, fontWeight = FontWeight.Bold)
                    Text(shown.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Typewriter(shown.text)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                    steps.indices.forEach { i ->
                        val active = i == index
                        Box(
                            Modifier.size(width = if (active) 16.dp else 7.dp, height = 7.dp)
                                .clip(CircleShape)
                                .background(if (active) HiveColors.Honey else MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                }
                if (!last) TextButton(onClick = onDone) { Text("Skip", maxLines = 1) }
                Spacer(Modifier.width(4.dp))
                Button(onClick = next) { Text(if (last) "Let's go" else "Next", maxLines = 1) }
            }
        }

        Box(Modifier.offset { IntOffset((scout.x + hoverX).roundToInt(), (scout.y + hoverY).roundToInt()) }) {
            Bee(BeeRole.Forager, size = scoutSize, facingRight = scoutTarget.x >= scout.x - 1f)
        }
    }
}

/** Reveals [text] letter by letter, like a game character talking. */
@Composable
private fun Typewriter(text: String) {
    var shown by remember(text) { mutableIntStateOf(0) }
    LaunchedEffect(text) {
        while (shown < text.length) {
            delay(14)
            shown++
        }
    }
    Box {
        // The full text reserves the space, so the bubble does not grow while Scout talks.
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.Transparent)
        Text(text.take(shown), style = MaterialTheme.typography.bodyMedium)
    }
}

/** A flat-topped hexagon filling the given box, the shape of every comb cell in Waggle. */
private fun hexPath(left: Float, top: Float, right: Float, bottom: Float) = Path().apply {
    val w = right - left
    val cy = (top + bottom) / 2
    moveTo(left + w * 0.25f, top)
    lineTo(left + w * 0.75f, top)
    lineTo(right, cy)
    lineTo(left + w * 0.75f, bottom)
    lineTo(left + w * 0.25f, bottom)
    lineTo(left, cy)
    close()
}
