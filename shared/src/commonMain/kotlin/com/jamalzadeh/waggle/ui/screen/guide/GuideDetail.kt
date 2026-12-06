package com.jamalzadeh.waggle.ui.screen.guide

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Hive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamalzadeh.waggle.domain.fieldguide.GuideEntry
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.HoneyCell
import com.jamalzadeh.waggle.ui.theme.HiveColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CardShape = RoundedCornerShape(28.dp)

/**
 * The card for one entry: its bee in a honey cell, then the two meanings. It never grows past
 * the height it is given; the text scrolls inside instead.
 *
 * @param hero Use the large centred header when there is room for it.
 * @param onClose Shown as a close button when the card floats over the comb.
 */
@Composable
internal fun GuideDetail(
    entry: GuideEntry,
    hero: Boolean,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val tint by animateColorAsState(sectionOf(entry.id).tint, tween(400), label = "tint")
    val index = guideEntries.indexOf(entry)
    Column(
        modifier
            .clip(CardShape)
            .background(Brush.verticalGradient(listOf(scheme.surfaceContainerHighest, scheme.surfaceContainer)))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(tint.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width / 2f, 0f),
                        radius = size.width * 0.85f,
                    ),
                )
            }
            .border(1.dp, Brush.verticalGradient(listOf(tint.copy(alpha = 0.75f), scheme.outlineVariant)), CardShape),
    ) {
        Box(Modifier.weight(1f, fill = false)) {
            AnimatedContent(
                targetState = entry,
                transitionSpec = {
                    val forward = guideEntries.indexOf(targetState) >= guideEntries.indexOf(initialState)
                    val way = if (forward) 1 else -1
                    (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { way * it / 3 } + fadeIn(tween(260)))
                        .togetherWith(slideOutHorizontally(tween(220)) { -way * it / 3 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = false))
                },
                contentKey = { it.id },
                label = "entry",
            ) { shown ->
                EntryPage(shown, hero, closeSpace = onClose != null)
            }
            if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onStep(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous name")
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${index + 1} of ${guideEntries.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(5.dp))
                val progress by animateFloatAsState((index + 1f) / guideEntries.size, tween(400), label = "progress")
                Box(Modifier.width(120.dp).height(4.dp).clip(CircleShape).background(scheme.outlineVariant)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(tint, CircleShape))
                }
            }
            IconButton(onClick = { onStep(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next name")
            }
        }
    }
}

@Composable
private fun EntryPage(entry: GuideEntry, hero: Boolean, closeSpace: Boolean) {
    val section = sectionOf(entry.id)
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (hero) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Medallion(entry, section.tint, cell = 132.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    entry.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                SectionTag(section)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Medallion(entry, section.tint, cell = 76.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).padding(end = if (closeSpace) 30.dp else 0.dp)) {
                    Text(entry.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    SectionTag(section)
                }
            }
        }
        Meaning(Icons.Filled.Hive, "IN THE HIVE", entry.inTheHive, scheme.primary, delayMillis = 90)
        Meaning(Icons.Filled.Dns, "ON YOUR SERVER", entry.onYourServer, scheme.tertiary, delayMillis = 190)
    }
}

@Composable
private fun SectionTag(section: GuideSection) {
    Text(
        section.title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = section.tint,
        maxLines = 1,
        modifier = Modifier
            .background(section.tint.copy(alpha = 0.14f), CircleShape)
            .border(1.dp, section.tint.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** The entry's bee in a cell that fills with honey, with pollen circling around it. */
@Composable
private fun Medallion(entry: GuideEntry, tint: Color, cell: Dp) {
    val orbit by rememberInfiniteTransition(label = "medallion").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing)),
        label = "orbit",
    )
    var level by remember { mutableFloatStateOf(0.06f) }
    val pop = remember { Animatable(0.5f) }
    LaunchedEffect(Unit) {
        level = 0.5f
        pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 260f))
    }
    Box(
        Modifier
            .size(cell * 1.34f)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(tint.copy(alpha = 0.32f), Color.Transparent), radius = size.minDimension / 2f),
                )
                val ring = size.minDimension * 0.455f
                for (i in 0 until 7) {
                    val angle = orbit + i * (2 * PI).toFloat() / 7f
                    val at = center + Offset(cos(angle) * ring, sin(angle) * ring * 0.86f)
                    val big = i % 2 == 0
                    drawCircle(
                        color = (if (big) HiveColors.Pollen else tint).copy(alpha = if (big) 0.9f else 0.6f),
                        radius = size.minDimension * (if (big) 0.021f else 0.013f),
                        center = at,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        HoneyCell(
            fill = level,
            color = tint,
            modifier = Modifier.width(cell).graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                rotationZ = (1f - pop.value) * -40f
            },
        ) {
            Bee(roleFor(entry.id), size = cell * 0.46f)
        }
    }
}

@Composable
private fun Meaning(icon: ImageVector, label: String, text: String, tint: Color, delayMillis: Long) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMillis)
        reveal.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
    }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = reveal.value
                translationY = (1f - reveal.value) * 20.dp.toPx()
            }
            .background(tint.copy(alpha = 0.08f), shape)
            .border(1.dp, tint.copy(alpha = 0.24f), shape)
            .padding(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = tint)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
