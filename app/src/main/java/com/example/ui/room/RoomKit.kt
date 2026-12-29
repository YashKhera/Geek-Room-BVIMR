package com.example.ui.room

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttendanceStatus
import com.example.data.ContributionStatus
import com.example.data.EventStatus
import com.example.data.MeetingStatus
import com.example.data.ProjectStatus
import com.example.ui.theme.LocalRoomColors
import com.example.ui.theme.RoomPaint

// ---- Pages -----------------------------------------------------------------------------------

/**
 * A working page: the painted wall carries the title and controls, and everything you read or edit
 * sits on one plain sheet below, so long lists stay calm.
 */
@Composable
fun RoomPage(
    title: String,
    onBack: (() -> Unit)? = null,
    controls: (@Composable ColumnScope.() -> Unit)? = null,
    /** Whether the controls are one short line that can sit next to the title when height is scarce. */
    controlsBeside: Boolean = false,
    fab: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // A phone on its side has no height to spare, so tabs and the main action share the title's line.
        val low = maxHeight < 420.dp && maxWidth >= 560.dp
        CompositionLocalProvider(LocalLowPage provides low) { PageBody(title, onBack, controls, controlsBeside && low && !largeText(), low, fab, content) }
    }
}

private val LocalLowPage = compositionLocalOf { false }

@Composable
private fun PageBody(
    title: String,
    onBack: (() -> Unit)?,
    controls: (@Composable ColumnScope.() -> Unit)?,
    beside: Boolean,
    low: Boolean,
    fab: (@Composable () -> Unit)?,
    content: @Composable BoxScope.() -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = if (onBack == null) 16.dp else 4.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(vertical = 8.dp).semantics { heading() }
            )
            if (beside && controls != null) Column(Modifier.weight(1f), content = controls) else Spacer(Modifier.weight(1f))
            if (low) fab?.invoke()
        }
        if (controls != null && !beside) {
            Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = controls)
        }
        Surface(
            Modifier.fillMaxWidth().weight(1f),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Box(Modifier.fillMaxSize()) {
                content()
                if (fab != null && !low) Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { fab() }
            }
        }
    }
}

/** Leaves room for the button that floats over the end of a list. */
val ListPadding = PaddingValues(bottom = 96.dp)

@Composable
fun RoomFab(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (LocalLowPage.current) {
        RoomButton(text, modifier, onClick = onClick)
        return
    }
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
        text = { Text(text, style = MaterialTheme.typography.labelLarge) },
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
    )
}

/** A heading inside a page or sheet, lined up with the rows below it. */
@Composable
fun SheetHeading(title: String, note: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    RoomHeading(title, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp), note, action, onAction)
}

/** Explanatory text lined up with the rows around it. */
@Composable
fun SheetText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomBottomSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(Modifier.weight(1f, fill = false), content = content)
        // The main window's messages are behind this sheet, so it shows its own.
        LocalFeedback.current.snackbars?.let { RoomSnackbars(it) }
    }
}

@Composable
fun RoomSnackbars(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = MaterialTheme.shapes.small,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    }
}

/** A form in a sheet. The save button stays in view however long the form is. */
@Composable
fun RoomFormSheet(
    title: String,
    saveLabel: String,
    canSave: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sending = rememberSending()
    RoomBottomSheet(onDismiss) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() }
        )
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
        RoomDivider()
        val hint = if (canSave) sending.slow else "Fill in everything marked * to save."
        if (hint != null) {
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)
            )
        }
        RoomButton(
            if (sending.active) "Saving" else saveLabel,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            enabled = canSave && !sending.active
        ) {
            sending.start()
            onSave()
        }
    }
}

/** The one button on the band. Waiting, it fades but stays readable. */
@Composable
fun bandButtonColors(): ButtonColors {
    val colors = LocalRoomColors.current
    return ButtonDefaults.buttonColors(
        containerColor = colors.bandAction, contentColor = colors.onBandAction,
        disabledContainerColor = colors.bandAction.copy(alpha = .6f), disabledContentColor = colors.onBandAction
    )
}

// ---- Controls --------------------------------------------------------------------------------

private val ButtonPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)

@Composable
fun RoomButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        contentPadding = ButtonPadding,
        modifier = modifier.heightIn(min = 48.dp)
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun RoomQuietButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
        contentPadding = ButtonPadding,
        modifier = modifier.heightIn(min = 48.dp)
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

/** Icon actions under a row. Pulled left so the first icon, not its touch area, lines up with the text. */
@Composable
fun RowActions(content: @Composable RowScope.() -> Unit) = Row(Modifier.offset(x = (-12).dp), content = content)

@Composable
fun EditButton(what: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Icons.Outlined.Edit, contentDescription = "Edit $what") }
}

@Composable
fun DeleteButton(what: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Outlined.Delete, contentDescription = "Delete $what", tint = MaterialTheme.colorScheme.error)
    }
}

/** Two to four choices side by side: page tabs, or one answer out of a few. */
@Composable
fun <T> RoomSwitcher(
    options: List<T>,
    selected: T?,
    text: (T) -> String,
    modifier: Modifier = Modifier,
    role: Role = Role.Tab,
    textStyle: TextStyle = MaterialTheme.typography.titleSmall,
    tag: (T) -> Modifier = { Modifier },
    onSelect: (T) -> Unit
) {
    val line = MaterialTheme.colorScheme.outline
    // With large text, three or four words no longer fit side by side, so they go two to a line.
    val perLine = if (options.size > 2 && largeText()) 2 else options.size
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, line, MaterialTheme.shapes.small)
            .selectableGroup()
    ) {
        options.chunked(perLine).forEachIndexed { lineIndex, choices ->
            if (lineIndex > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            Row(Modifier.height(IntrinsicSize.Min)) {
                choices.forEachIndexed { i, option ->
                    val on = option == selected
                    if (i > 0) Box(Modifier.fillMaxHeight().width(1.dp).background(line))
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .selectable(selected = on, role = role, onClick = { onSelect(option) })
                            .then(tag(option))
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text(option),
                            style = textStyle,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RoomChip(text: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        label = { Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 8.dp)) },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled, selected = selected, borderColor = MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
    )
}

/**
 * One choice from a list. In a form every option is in view; on the wall ([edge] set), or when the
 * list can grow without limit, it is one row that scrolls sideways.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> RoomChoices(
    options: List<T>,
    selected: T?,
    text: (T) -> String,
    label: String? = null,
    edge: Dp = 0.dp,
    onSelect: (T) -> Unit
) {
    Column {
        if (label != null) FieldLabel(label, Modifier.padding(horizontal = edge))
        if (edge == 0.dp && options.size <= 9) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option -> RoomChip(text(option), option == selected) { onSelect(option) } }
            }
        } else Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = edge),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) { options.forEach { option -> RoomChip(text(option), option == selected) { onSelect(option) } } }
    }
}

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
fun RoomField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    lines: Int = 1,
    hint: String? = null,
    note: String? = null,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = hint?.let { { Text(it) } },
        supportingText = note?.let { { Text(it) } },
        singleLine = lines == 1,
        minLines = if (lines == 1) 1 else 2,
        maxLines = lines,
        textStyle = textStyle,
        keyboardOptions = keyboard,
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/** Search carries its label inside the box, so nothing floats onto the wall behind it. */
@Composable
fun RoomSearch(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(label) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (value.isEmpty()) null else {
            { IconButton(onClick = { onChange("") }) { Icon(Icons.Outlined.Close, contentDescription = "Clear search") } }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label }
    )
}

/** The whole line is the switch, so it is easy to hit. */
@Composable
fun RoomSwitch(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

// ---- Labels ----------------------------------------------------------------------------------

/** How loudly a label speaks. The words always carry the meaning; the colour only helps you find it. */
enum class Tone { NOW, DONE, NEXT, QUIET, WRONG, MARKED }

@Composable
fun RoomTag(text: String, tone: Tone = Tone.QUIET, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val (paper, ink) = when (tone) {
        Tone.NOW -> RoomPaint.TomatoDeep to Color.White
        Tone.DONE -> scheme.primary to scheme.onPrimary
        Tone.NEXT -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        Tone.QUIET -> scheme.surfaceVariant to scheme.onSurface
        Tone.WRONG -> scheme.errorContainer to scheme.onErrorContainer
        // Picked out by a person, whatever state it is in.
        Tone.MARKED -> RoomPaint.Marigold to RoomPaint.Ink
    }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(MaterialTheme.shapes.extraSmall).background(paper).padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
fun StatusTag(status: MeetingStatus) = RoomTag(
    status.label, when (status) { MeetingStatus.LIVE -> Tone.NOW; MeetingStatus.SCHEDULED -> Tone.NEXT; MeetingStatus.CLOSED -> Tone.QUIET }
)

@Composable
fun StatusTag(status: AttendanceStatus) = RoomTag(
    status.label, when (status) {
        AttendanceStatus.PRESENT -> Tone.DONE
        AttendanceStatus.LATE -> Tone.QUIET
        AttendanceStatus.EXCUSED -> Tone.QUIET
        AttendanceStatus.ABSENT -> Tone.WRONG
    }
)

@Composable
fun StatusTag(status: EventStatus) = RoomTag(
    status.label, when (status) {
        EventStatus.ONGOING -> Tone.NOW
        EventStatus.UPCOMING -> Tone.NEXT
        EventStatus.PLANNING -> Tone.QUIET
        EventStatus.COMPLETED -> Tone.DONE
    }
)

@Composable
fun StatusTag(status: ContributionStatus) = RoomTag(
    status.label, when (status) {
        ContributionStatus.ASSIGNED -> Tone.QUIET
        ContributionStatus.IN_PROGRESS -> Tone.NEXT
        ContributionStatus.COMPLETED -> Tone.DONE
        ContributionStatus.BLOCKED -> Tone.WRONG
    }
)

@Composable
fun StatusTag(status: ProjectStatus) = RoomTag(
    status.label, when (status) {
        ProjectStatus.PLANNING, ProjectStatus.ARCHIVED -> Tone.QUIET
        ProjectStatus.IN_PROGRESS -> Tone.NEXT
        ProjectStatus.SHIPPED -> Tone.DONE
    }
)

/** Codes people read out loud, spaced so the characters do not run together. */
@Composable
fun CodeText(code: String?, modifier: Modifier = Modifier, large: Boolean = false) {
    val style = if (large) MaterialTheme.typography.displayMedium else MaterialTheme.typography.titleMedium
    Text(code ?: "Loading", style = style.copy(letterSpacing = if (code == null) 0.sp else if (large) 4.sp else 2.sp), modifier = modifier)
}

// ---- The room's objects, small ---------------------------------------------------------------

/** An event's banner: its colour says where the event stands, and it hangs lower the more ready it is. */
@Composable
fun Pennant(percent: Int, status: EventStatus, modifier: Modifier = Modifier) {
    val color = when (status) {
        EventStatus.ONGOING -> RoomPaint.TomatoDeep
        EventStatus.UPCOMING -> RoomPaint.Sky
        EventStatus.PLANNING -> RoomPaint.Marigold
        EventStatus.COMPLETED -> if (LocalRoomColors.current.dark) RoomPaint.White else RoomPaint.Maroon
    }
    val rod = MaterialTheme.colorScheme.onSurface
    Box(modifier.size(48.dp, 62.dp).clearAndSetSemantics { }, contentAlignment = Alignment.TopCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val low = size.height * (.62f + .38f * percent.coerceIn(0, 100) / 100f)
            val inset = size.width * .08f
            drawPath(Path().apply {
                moveTo(inset, 0f)
                lineTo(size.width - inset, 0f)
                lineTo(size.width - inset, low)
                lineTo(size.width / 2f, low - size.height * .16f)
                lineTo(inset, low)
                close()
            }, color)
            drawLine(rod, Offset(0f, 2.dp.toPx() / 2), Offset(size.width, 2.dp.toPx() / 2), strokeWidth = 3.dp.toPx())
        }
        Text(
            "$percent%",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = with(LocalDensity.current) { 13.dp.toSp() }),
            color = inkOn(color),
            modifier = Modifier.padding(top = 9.dp)
        )
    }
}

/** A project from the bench: a tall box once it has shipped, a flat one until then. */
@Composable
fun BuildBox(shipped: Boolean, index: Int, modifier: Modifier = Modifier) {
    val colors = listOf(RoomPaint.Tomato, RoomPaint.Sky, RoomPaint.Marigold)
    val color = colors[index.mod(colors.size)]
    Canvas(modifier.size(44.dp, 48.dp).clearAndSetSemantics { }) {
        val half = size.width / 2f
        val rise = half * .5f
        val tall = if (shipped) size.height - 2 * rise else size.height * .2f
        val floor = size.height - rise
        fun face(tint: Float, vararg points: Float) = drawPath(Path().apply {
            moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
            close()
        }, lerp(color, RoomPaint.Ink, tint))
        face(.24f, 0f, floor, half, size.height, half, size.height - tall, 0f, floor - tall)
        face(.12f, half, size.height, size.width, floor, size.width, floor - tall, half, size.height - tall)
        face(0f, 0f, floor - tall, half, size.height - tall, size.width, floor - tall, half, floor - rise - tall)
    }
}
