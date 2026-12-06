@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.jamalzadeh.waggle.ui.screen.guide

import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.domain.fieldguide.GuideEntry
import com.jamalzadeh.waggle.ui.common.WaggleTopBar
import com.jamalzadeh.waggle.ui.components.HexagonShape
import com.jamalzadeh.waggle.ui.components.HoneycombBackground
import com.jamalzadeh.waggle.ui.theme.HiveColors

/**
 * The Field Guide as one honeycomb: every bee name is a cell, coloured by its section.
 * Tapping a cell opens its card. Wide windows keep the card beside the comb; on narrow ones
 * it grows out of the tapped cell and floats over the comb.
 */
@Composable
fun FieldGuideScreen(onBack: () -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var sectionName by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    // Where the tapped cell is, so the floating card can grow out of it.
    var origin by remember { mutableStateOf<Offset?>(null) }

    val section = GuideSection.entries.firstOrNull { it.name == sectionName }
    val selected = guideEntries.firstOrNull { it.id == selectedId }
    val lit = remember(section, query) {
        guideEntries.filter { (section == null || sectionOf(it.id) == section) && matches(it, query) }.mapTo(HashSet()) { it.id }
    }
    val hint = when {
        query.isNotBlank() && lit.isEmpty() -> "No bee by that name."
        query.isNotBlank() -> "${lit.size} of ${guideEntries.size} names match."
        section != null -> section.about
        else -> "Tap a cell to see what it means in the hive and on your server."
    }
    val rosterFaded = section != null && section != GuideSection.Guard
    fun step(from: GuideEntry, by: Int) {
        val count = guideEntries.size
        selectedId = guideEntries[(guideEntries.indexOf(from) + by + count) % count].id
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        val roomy = maxHeight >= 700.dp
        val panelWidth = (maxWidth * 0.34f).coerceIn(340.dp, 440.dp)
        val cellTarget = when {
            maxWidth < 600.dp -> 86.dp
            maxWidth < 840.dp -> 112.dp
            maxWidth < 1100.dp -> 100.dp
            else -> 128.dp
        }
        HoneycombBackground(Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { WaggleTopBar("Field Guide", "Every bee name in Waggle", onBack) },
        ) { padding ->
            if (wide) {
                val shown = selected ?: guideEntries.first()
                Row(
                    Modifier.padding(padding).fillMaxSize().wrapContentWidth().widthIn(max = 1360.dp).padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        GuideControls(query, { query = it }, section, hint) { picked ->
                            sectionName = picked?.name
                            // Keep the card in step with the section the reader just picked.
                            if (picked != null) selectedId = guideEntries.first { sectionOf(it.id) == picked }.id
                        }
                        Spacer(Modifier.height(14.dp))
                        GuideComb(guideEntries, lit, shown.id, targetCell = cellTarget, onSelect = { entry, _ -> selectedId = entry.id })
                        Spacer(Modifier.height(22.dp))
                        ForagerRoster(query, rosterFaded, onOpen = { selectedId = FieldGuide.Foragers.id })
                        Spacer(Modifier.height(24.dp))
                    }
                    GuideDetail(
                        entry = shown,
                        hero = roomy,
                        onStep = { step(shown, it) },
                        modifier = Modifier.width(panelWidth).padding(bottom = 20.dp),
                    )
                }
            } else {
                Column(
                    Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                ) {
                    GuideControls(query, { query = it }, section, hint) { picked -> sectionName = picked?.name }
                    Spacer(Modifier.height(12.dp))
                    GuideComb(
                        guideEntries,
                        lit,
                        selectedId,
                        targetCell = cellTarget,
                        onSelect = { entry, center ->
                            origin = center
                            selectedId = entry.id
                        },
                    )
                    Spacer(Modifier.height(20.dp))
                    ForagerRoster(
                        query,
                        rosterFaded,
                        onOpen = {
                            origin = null
                            selectedId = FieldGuide.Foragers.id
                        },
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        // Drawn over the top bar too, so the whole screen dims behind the card.
        if (!wide) {
            // Back closes the open card first, like a dialog, before leaving the guide.
            BackHandler(enabled = selected != null) { selectedId = null }
            FloatingDetail(
                selected = selected,
                origin = origin,
                hero = roomy,
                onStep = { by -> selected?.let { step(it, by) } },
                onClose = { selectedId = null },
            )
        }
    }
}

@Composable
private fun GuideControls(
    query: String,
    onQuery: (String) -> Unit,
    section: GuideSection?,
    hint: String,
    onSection: (GuideSection?) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 760.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SectionChips(section, onSection, Modifier.weight(1f))
                    SearchField(query, onQuery, Modifier.width(250.dp))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SearchField(query, onQuery, Modifier.fillMaxWidth())
                    SectionChips(section, onSection, Modifier.fillMaxWidth())
                }
            }
        }
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall,
            color = if (query.isNotBlank() && hint.startsWith("No ")) HiveColors.Nectar else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = modifier,
        singleLine = true,
        placeholder = { Text("Search the guide", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") }
            }
        },
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f),
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

@Composable
private fun SectionChips(section: GuideSection?, onSection: (GuideSection?) -> Unit, modifier: Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionChip("All", HiveColors.Wax, section == null) { onSection(null) }
        GuideSection.entries.forEach { item ->
            // Tapping the lit chip again goes back to the whole comb.
            SectionChip(item.title, item.tint, section == item) { onSection(if (section == item) null else item) }
        }
    }
}

@Composable
private fun SectionChip(label: String, tint: Color, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = { Box(Modifier.size(11.dp).background(tint, HexagonShape())) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f),
            selectedContainerColor = tint.copy(alpha = 0.24f),
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = tint.copy(alpha = 0.3f),
            selectedBorderColor = tint,
            selectedBorderWidth = 1.5.dp,
        ),
    )
}

/** The card for narrow windows: it flips out of the tapped cell and dims the comb behind it. */
@Composable
private fun FloatingDetail(
    selected: GuideEntry?,
    origin: Offset?,
    hero: Boolean,
    onStep: (Int) -> Unit,
    onClose: () -> Unit,
) {
    // Keeps the last entry on screen while the card shrinks away.
    var shown by remember { mutableStateOf(selected) }
    val open = remember { Animatable(0f) }
    LaunchedEffect(selected) {
        if (selected != null) {
            shown = selected
            open.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 300f))
        } else {
            open.animateTo(0f, tween(170))
            shown = null
        }
    }
    val entry = shown ?: return
    var corner by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { corner = it.positionInRoot() }) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black.copy(alpha = 0.62f * open.value.coerceIn(0f, 1f))) }
                .pointerInput(Unit) { detectTapGestures { onClose() } },
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = open.value
                    if (origin != null && size.width > 0f && size.height > 0f) {
                        transformOrigin = TransformOrigin((origin.x - corner.x) / size.width, (origin.y - corner.y) / size.height)
                    }
                    val scale = 0.1f + 0.9f * p
                    scaleX = scale
                    scaleY = scale
                    alpha = (p * 1.8f).coerceIn(0f, 1f)
                    rotationY = (1f - p) * 70f
                    cameraDistance = 14f * density
                }
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            GuideDetail(
                entry = entry,
                hero = hero,
                onStep = onStep,
                onClose = onClose,
                // Swallow taps so only the dimmed area around the card closes it.
                modifier = Modifier.widthIn(max = 460.dp).pointerInput(Unit) { detectTapGestures { } },
            )
        }
    }
}
