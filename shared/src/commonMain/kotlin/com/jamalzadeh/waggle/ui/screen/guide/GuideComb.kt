package com.jamalzadeh.waggle.ui.screen.guide

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamalzadeh.waggle.domain.fieldguide.GuideEntry
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.HexagonShape
import com.jamalzadeh.waggle.ui.components.HoneyTextShadow
import com.jamalzadeh.waggle.ui.components.HoneycombGrid
import com.jamalzadeh.waggle.ui.components.hexagonPath
import com.jamalzadeh.waggle.ui.theme.HiveColors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.min

private val CombGap = 8.dp
private val TileShape = HexagonShape(cornerFraction = 0.08f)

/**
 * All guide entries as one honeycomb that fills the width. Cells outside [lit] stay in place
 * but fade back, so the comb never jumps around while filtering.
 *
 * @param onSelect Gets the entry and the centre of its cell in root coordinates.
 */
@Composable
internal fun GuideComb(
    entries: List<GuideEntry>,
    lit: Set<String>,
    selectedId: String?,
    targetCell: Dp,
    onSelect: (GuideEntry, Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    // One light sweep shared by every cell, instead of an animation per cell.
    val sweep = rememberInfiniteTransition(label = "comb").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing)),
        label = "sweep",
    )
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gapX = CombGap * 0.866f
        val columns = (((maxWidth - targetCell) / (targetCell * 0.75f + gapX)).toInt() + 1).coerceIn(1, entries.size.coerceAtLeast(1))
        // Stretch the cells so the comb uses the full width; the half dp keeps rounding from dropping a column.
        val cell = ((maxWidth - gapX * (columns - 1)) / (0.75f * (columns - 1) + 1f) - 0.5.dp).coerceIn(56.dp, targetCell * 1.3f)
        val slots = remember(entries, columns) { combSlots(entries.size, columns) }
        HoneycombGrid(count = slots.size, cellSize = cell, spacing = CombGap) { slot ->
            val index = slots[slot]
            if (index >= 0) {
                val entry = entries[index]
                GuideTile(
                    entry = entry,
                    cell = cell,
                    index = index,
                    lit = entry.id in lit,
                    selected = entry.id == selectedId,
                    sweep = sweep,
                    onClick = { center -> onSelect(entry, center) },
                )
            }
        }
    }
}

/**
 * Fills the comb column by column, so neighbours in the list (and so each section) stay
 * together as a band. Returns, for every grid slot in row order, the entry index or -1.
 */
private fun combSlots(count: Int, columns: Int): IntArray {
    val rows = (count + columns - 1) / columns
    val spare = count % columns
    // Columns that sit higher take the extra cells first, which keeps the bottom edge even.
    val longer = ((0 until columns step 2) + (1 until columns step 2)).take(spare).toSet()
    val slots = IntArray(rows * columns) { -1 }
    var next = 0
    for (column in 0 until columns) {
        val height = count / columns + if (column in longer) 1 else 0
        for (row in 0 until height) slots[row * columns + column] = next++
    }
    return slots
}

private class TilePlace {
    var center: Offset = Offset.Zero
}

@Composable
private fun GuideTile(
    entry: GuideEntry,
    cell: Dp,
    index: Int,
    lit: Boolean,
    selected: Boolean,
    sweep: State<Float>,
    onClick: (Offset) -> Unit,
) {
    val tint = sectionOf(entry.id).tint
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val bright = lit || selected
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.93f
            selected || hovered -> 1.04f
            !bright -> 0.9f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "scale",
    )
    val alpha by animateFloatAsState(if (bright) 1f else 0.26f, tween(260), label = "alpha")
    val glow by animateFloatAsState(
        if (selected) {
            1f
        } else if (hovered) {
            0.45f
        } else {
            0f
        },
        tween(260),
        label = "glow",
    )
    // Cells pop in one after another when the comb first appears.
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 26L)
        enter.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 260f))
    }
    val place = remember { TilePlace() }
    // 0 until the sweep reaches this cell, so resting cells are not redrawn every frame.
    val density = LocalDensity.current
    val shine by remember(density) {
        val band = with(density) { 130.dp.toPx() }
        val travel = with(density) { 2600.dp.toPx() }
        val lead = with(density) { 300.dp.toPx() }
        derivedStateOf {
            (1f - abs(place.center.x + place.center.y - (sweep.value * travel - lead)) / band).coerceAtLeast(0f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { place.center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) }
            .graphicsLayer {
                val s = scale * enter.value
                scaleX = s
                scaleY = s
                this.alpha = alpha * enter.value.coerceIn(0f, 1f)
            }
            .clip(TileShape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button) {
                onClick(place.center)
            }
            .drawWithCache {
                val hex = hexagonPath(size, cornerRadius = 0.08f * min(size.width, size.height))
                val body = Brush.verticalGradient(listOf(lerp(Color(0xFF2E2216), tint, 0.14f), Color(0xFF181109)))
                val pool = Brush.verticalGradient(
                    listOf(Color.Transparent, tint.copy(alpha = 0.30f)),
                    startY = size.height * 0.42f,
                    endY = size.height,
                )
                val border = Brush.linearGradient(
                    listOf(HiveColors.Wax.copy(alpha = 0.55f), tint.copy(alpha = 0.9f), lerp(tint, Color.Black, 0.35f)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
                // The shape clip hides the outer half of each stroke, so widths are doubled.
                val stroke = 4.dp.toPx()
                onDrawBehind {
                    drawPath(hex, body)
                    drawPath(hex, pool)
                    if (glow > 0f) {
                        drawPath(hex, tint.copy(alpha = 0.24f * glow))
                        drawPath(hex, tint.copy(alpha = 0.55f * glow), style = Stroke(stroke * 2.4f))
                    }
                    drawPath(hex, border, style = Stroke(stroke))
                    if (shine > 0f) {
                        drawPath(hex, HiveColors.Wax.copy(alpha = 0.10f * shine))
                        drawPath(hex, Color.White.copy(alpha = 0.55f * shine), style = Stroke(stroke))
                    }
                }
            }
            .padding(horizontal = cell * 0.11f, vertical = cell * 0.05f),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Bee(roleFor(entry.id), size = cell * 0.30f, flapping = selected || hovered)
        Text(
            // Long names break between words here, where the cell is widest, not at its edge.
            if (entry.name.length >= if (cell < 124.dp) 10 else 13) entry.name.breakAtLastSpace() else entry.name,
            style = MaterialTheme.typography.labelMedium.copy(shadow = HoneyTextShadow),
            fontWeight = FontWeight.Bold,
            fontSize = when {
                cell < 92.dp -> 10.5.sp
                cell < 108.dp -> 11.sp
                cell < 128.dp -> 12.sp
                else -> 14.sp
            },
            lineHeight = if (cell < 128.dp) 13.sp else 16.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun String.breakAtLastSpace(): String {
    val at = lastIndexOf(' ')
    return if (at < 0) this else replaceRange(at, at + 1, "\n")
}
