package com.example.ui.room

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalRoomColors
import com.example.ui.theme.RoomPaint

internal val tagColors = listOf(RoomPaint.Tomato, RoomPaint.White, RoomPaint.Sky, RoomPaint.Maroon)

internal fun inkOn(color: Color) =
    if (color == RoomPaint.Tomato || color == RoomPaint.TomatoDeep || color == RoomPaint.Maroon) Color.White else RoomPaint.Ink

/** A name tag on its hook: the app's mark for a person who is in the room. */
@Composable
fun NameTag(text: String, description: String, index: Int, modifier: Modifier = Modifier, width: Dp = 58.dp, swing: Boolean = false) {
    val night = LocalRoomColors.current.dark
    val palette = if (night) tagColors.map { if (it == RoomPaint.Maroon) RoomPaint.Marigold else it } else tagColors
    val color = palette[index.mod(palette.size)]
    val hook = MaterialTheme.colorScheme.onBackground
    // Your own tag swings on its hook as it is hung up. Follows the phone's animation setting.
    val angle = remember { Animatable(if (swing) 16f else 0f) }
    LaunchedEffect(swing) { if (swing) angle.animateTo(0f, spring(dampingRatio = .28f, stiffness = 90f)) }
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = angle.value
                transformOrigin = TransformOrigin(.5f, .06f)
            }
            .size(width, width * 1.26f).clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            val w = size.width
            val top = w * .22f
            drawPath(Path().apply {
                moveTo(w * .2f, top)
                lineTo(w * .8f, top)
                lineTo(w, top + w * .2f)
                lineTo(w, size.height)
                lineTo(0f, size.height)
                lineTo(0f, top + w * .2f)
                close()
            }, color)
            val hole = Offset(w / 2f, top + w * .16f)
            drawCircle(Color.Black, w * .075f, hole, blendMode = BlendMode.Clear)
            drawLine(hook, Offset(w / 2f, w * .08f), hole, strokeWidth = w * .045f)
            drawCircle(hook, w * .075f, Offset(w / 2f, w * .08f))
        }
        Text(
            text = text,
            // Sized to the tag, not to the text setting, because it has to fit; TalkBack reads the full name.
            style = MaterialTheme.typography.titleLarge.copy(fontSize = with(LocalDensity.current) { (width * .29f).toSp() }),
            color = inkOn(color),
            maxLines = 1,
            modifier = Modifier.padding(bottom = width * .1f)
        )
    }
}

@Composable
fun RoomHeading(title: String, modifier: Modifier = Modifier, note: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        if (note != null) Text(note, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        if (action != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(start = 12.dp)) {
                Text(action, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            }
        }
    }
}

/** One sheet of board that holds related rows, instead of a card for each. */
@Composable
fun RoomSheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) { Column(content = content) }
}

@Composable
fun RoomDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

/** A row on a [RoomSheet]: what it is on the left, where it stands on the right. */
@Composable
fun RoomRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    detailLines: Int = 1,
    onClick: (() -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    // Large text needs the full width, so labels and buttons move under the words.
    val large = largeText()
    val drop = large && trailing != null && detail != null
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            leading?.invoke()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!detail.isNullOrBlank()) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (large) detailLines * 2 else detailLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!drop) trailing?.invoke(this)
        }
        if (drop) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { trailing?.invoke(this) }
        }
        below?.invoke()
    }
}

/** A bare piece of the room, for a list with nothing in it yet. */
enum class RoomArt { HOOKS, RODS, BENCH, BOARD }

@Composable
fun EmptySpot(art: RoomArt, modifier: Modifier = Modifier) {
    val night = LocalRoomColors.current.dark
    val wall = if (night) Color(0xFF356273) else RoomPaint.Sky
    val wood = if (night) RoomPaint.Ink else RoomPaint.Maroon
    Canvas(modifier.size(64.dp, 52.dp).clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        val line = 3.dp.toPx()
        drawRect(wall)
        when (art) {
            RoomArt.HOOKS -> for (row in 0..1) for (i in 0..2) {
                val at = Offset(w * (.2f + .3f * i), h * (.24f + .42f * row))
                drawLine(wood, at, at + Offset(0f, h * .13f), strokeWidth = line)
                drawCircle(wood, line, at)
            }
            RoomArt.RODS -> for (i in 0..1) {
                val left = w * (.1f + .47f * i)
                val y = h * .28f
                drawLine(wood, Offset(left, y), Offset(left + w * .33f, y), strokeWidth = line)
                drawCircle(wood, line, Offset(left, y))
                drawCircle(wood, line, Offset(left + w * .33f, y))
            }
            RoomArt.BENCH -> {
                drawRect(if (night) Color(0xFF5D1F18) else Color(0xFFC9462F), Offset(0f, h * .78f), Size(w, h * .22f))
                drawRect(wood, Offset(w * .2f, h * .52f), Size(line * 1.4f, h * .38f))
                drawRect(wood, Offset(w * .8f - line * 1.4f, h * .52f), Size(line * 1.4f, h * .38f))
                drawRect(RoomPaint.Marigold, Offset(w * .12f, h * .42f), Size(w * .76f, h * .13f))
            }
            RoomArt.BOARD -> {
                drawRect(wood, Offset(w * .16f, h * .16f), Size(w * .68f, h * .68f))
                drawRect(RoomPaint.Marigold, Offset(w * .16f + line, h * .16f + line), Size(w * .68f - 2 * line, h * .68f - 2 * line))
                drawCircle(RoomPaint.Tomato, line * .9f, Offset(w * .35f, h * .36f))
                drawCircle(RoomPaint.Tomato, line * .9f, Offset(w * .65f, h * .36f))
            }
        }
    }
}

/** Says what is missing and what happens next, on the same board the content would use. */
@Composable
fun RoomNote(title: String, message: String, art: RoomArt? = null, action: String? = null, onAction: () -> Unit = {}) {
    RoomSheet {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (art != null) EmptySpot(art)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (action != null) {
            RoomDivider()
            RoomRow(action, onClick = onAction) { Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp)) }
        }
    }
}

/** How ready something is. Square ended and flat, like tape on the wall. */
@Composable
fun ReadyBar(percent: Int, modifier: Modifier = Modifier) {
    val share by animateFloatAsState(percent.coerceIn(0, 100) / 100f, tween(500, easing = FastOutSlowInEasing), label = "ready")
    Box(modifier.fillMaxWidth().height(10.dp).background(LocalRoomColors.current.track)) {
        Box(Modifier.fillMaxWidth(share).height(10.dp).background(MaterialTheme.colorScheme.primary))
    }
}

/** True when the phone's text size is set well above normal. */
@Composable
internal fun largeText(): Boolean = LocalDensity.current.fontScale >= 1.3f
