package com.ptkdrake.valime.ui.components

import android.os.Build
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ptkdrake.valime.ui.theme.LocalMidnightAccent
import com.ptkdrake.valime.ui.theme.Midnight

/** One destination; the label remains available to accessibility services. */
@Immutable
data class FloatingNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

/** The capsule's one height; scrolling no longer changes it. */
val FloatingNavBarExpandedHeight = 56.dp
val FloatingNavBarMargin = 12.dp

private val IconSize = 22.dp
private val BarPadding = 6.dp
private val BarShape = RoundedCornerShape(20.dp)

// A gentle top light keeps the glass character without a white sheen across the icons.
// The nearly opaque center preserves contrast when bright artwork scrolls behind the bar.
// Built from the theme, so they are rebuilt only when the theme changes.
@Composable
private fun barGlass(): Brush {
    val top = Midnight.Line2
    val middle = Midnight.Panel2
    val bottom = Midnight.Bg2
    return remember(top, middle, bottom) {
        Brush.verticalGradient(
            0f to top.copy(alpha = 0.88f),
            0.4f to middle.copy(alpha = 0.96f),
            1f to bottom.copy(alpha = 0.98f),
        )
    }
}

/**
 * Live glass: what scrolls behind the bar, blurred and darkened enough that the idle icons keep
 * their contrast over a white poster. The tint is the painted glass's own middle colour.
 */
@Composable
private fun barBlur(): HazeStyle {
    val background = Midnight.Bg
    val tint = Midnight.Panel2
    return remember(background, tint) {
        HazeStyle(
            backgroundColor = background,
            tint = HazeTint(tint.copy(alpha = 0.62f)),
            blurRadius = 22.dp,
            noiseFactor = 0.04f,
        )
    }
}

@Composable
private fun barRim(): Brush {
    val top = Midnight.Text2
    val middle = Midnight.Line2
    val bottom = Midnight.Line
    return remember(top, middle, bottom) {
        Brush.verticalGradient(
            0f to top.copy(alpha = 0.18f),
            0.5f to middle.copy(alpha = 0.45f),
            1f to bottom.copy(alpha = 0.35f),
        )
    }
}

/**
 * A quiet, softly shaded glass surface with one fixed, equal slot per destination. The current one
 * lights a pill behind its icon and names itself underneath, inside its own slot; nothing else
 * moves, so every icon keeps its place whichever page is open.
 *
 * One fixed height. The bar used to trim to a compact height on a downward scroll and grow back
 * on an upward one, a leftover of the Nuvio-style labelled bar; on this pill design the 4 dp step
 * read only as the bar twitching under the thumb.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun FloatingNavigationBar(
    items: List<FloatingNavItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    /** The content behind the bar, blurred through it on Android 12+; null keeps painted glass. */
    backdrop: HazeState? = null,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = bottomInset + FloatingNavBarMargin),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // RenderEffect arrived in Android 12; below it Haze only lays a flat scrim, which is worse
        // than the painted glass, so older phones keep that.
        val blurred = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val inner = maxWidth - BarPadding * 2
        // Every destination owns an equal slot, whichever is current, so an icon sits at the same
        // x on every tab. The pill used to open around the current one and push its neighbours
        // aside — Search moved by ~30dp between Home and Settings — so the thumb could not learn
        // where anything was.
        val slotWidth = if (items.isEmpty()) inner else inner / items.size
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(FloatingNavBarExpandedHeight)
                .shadow(6.dp, BarShape)
                .clip(BarShape)
                .then(
                    if (blurred) {
                        // A third of the resolution: the blur discards that detail anyway. On an
                        // S25 it cut the GPU 90th percentile while scrolling from 10ms to 6ms
                        // (painted glass: 4ms) with no visible difference.
                        Modifier.hazeEffect(backdrop!!, barBlur()) { inputScale = HazeInputScale.Fixed(0.33f) }
                    } else {
                        Modifier.background(barGlass())
                    },
                )
                .border(1.dp, barRim(), BarShape)
                .padding(horizontal = BarPadding)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                FloatingNavIcon(
                    item = item,
                    selected = item.route == selectedRoute,
                    // A long name ("Danh sách của tôi") may spill into the empty label space of
                    // the slots beside it; it never moves an icon.
                    labelMaxWidth = slotWidth * 1.8f,
                    onClick = { onSelect(item.route) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * A round action floating beside the capsule, in the capsule's own glass, rim and shadow, so it
 * reads as part of the same chrome rather than a Material FAB dropped on top of it. Blurred exactly
 * when the capsule is: with Navigation glass off, or below Android 12, it is the painted glass too.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun FloatingNavDisc(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: HazeState? = null,
    icon: @Composable () -> Unit,
) {
    val blurred = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(
        modifier = modifier
            .size(FloatingNavDiscSize)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .then(
                if (blurred) {
                    Modifier.hazeEffect(backdrop!!, barBlur()) { inputScale = HazeInputScale.Fixed(0.33f) }
                } else {
                    Modifier.background(barGlass())
                },
            )
            .border(1.dp, barRim(), CircleShape)
            .clickable(onClickLabel = contentDescription, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        icon()
    }
}

/** A touch under the capsule's 56dp, so the disc reads as its companion rather than its rival. */
val FloatingNavDiscSize = 52.dp

/**
 * One tab in its fixed slot: the icon over a pill that fills in when the tab is current, and the
 * name beneath it. Both hang off one [progress] value read only in layout and draw, so the
 * animation never recomposes. The icon sits at the same height in every slot whether or not its
 * name is showing; an idle tab leaves the name's line empty rather than recentring its icon.
 */
@Composable
private fun FloatingNavIcon(
    item: FloatingNavItem,
    selected: Boolean,
    labelMaxWidth: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalMidnightAccent.current
    val idleTint = Midnight.Text2
    val activeTint = Midnight.OnAccent
    val labelColor = Midnight.Text
    val progress = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected) { progress.animateTo(if (selected) 1f else 0f, PillSpring) }
    val p = { progress.value.coerceIn(0f, 1f) }
    Layout(
        modifier = modifier
            .fillMaxHeight()
            // The whole slot is the touch target. No ripple: the pill filling under the finger is
            // the press feedback.
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = null,
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = item.label },
        content = {
            Box(
                modifier = Modifier
                    .size(IndicatorWidth, IndicatorHeight)
                    .clip(PillShape)
                    .drawBehind { drawRect(accent.copy(alpha = accent.alpha * p())) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = idleTint,
                    modifier = Modifier.size(IconSize),
                )
                // The lit glyph fades in over the idle one, so the colour change rides the pill.
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = activeTint,
                    modifier = Modifier.size(IconSize).graphicsLayer { alpha = p() },
                )
            }
            // The bar is a fixed 56dp, so the name grows with the system font only up to 1.3x; past
            // that it would be clipped by the bar, and the icon's own description carries the name.
            val fontScale = LocalDensity.current.fontScale
            val labelScale = if (fontScale > MaxLabelFontScale) MaxLabelFontScale / fontScale else 1f
            Text(
                item.label,
                color = labelColor,
                fontSize = LabelSize * labelScale,
                lineHeight = LabelLineHeight * labelScale,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .graphicsLayer { alpha = ((p() - 0.35f) / 0.65f).coerceIn(0f, 1f) }
                    .clearAndSetSemantics {},
            )
        },
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val indicator = measurables[0].measure(Constraints())
        val label = measurables[1].measure(Constraints(maxWidth = labelMaxWidth.roundToPx()))
        val gap = LabelGap.roundToPx()
        val top = (h - indicator.height - gap - label.height) / 2
        layout(w, h) {
            indicator.place((w - indicator.width) / 2, top)
            // Centred on the slot even when wider than it: the slots beside have no name showing.
            label.place((w - label.width) / 2, top + indicator.height + gap)
        }
    }
}

/** Critically damped enough not to overshoot the bar's width, soft enough to read as motion. */
private val PillSpring = spring<Float>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
private val PillShape = RoundedCornerShape(50)

/** The lit pill behind the current icon, and the name under it, inside the 56dp bar. */
private val IndicatorWidth = 52.dp
private val IndicatorHeight = 28.dp
private val LabelGap = 2.dp
private val LabelSize = 11.sp
private val LabelLineHeight = 13.sp
private const val MaxLabelFontScale = 1.3f
