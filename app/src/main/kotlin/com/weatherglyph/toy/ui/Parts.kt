package com.weatherglyph.toy.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.weatherglyph.toy.R

private val Card = RoundedCornerShape(20.dp)
private val Pill = RoundedCornerShape(28.dp)

/** Below the status bar, which is the inset. */
private val PageTop = Space.l

/** A screen: fills the height so that the end can sit at the bottom, and scrolls when it does not fit. */
@Composable
internal fun Page(top: Dp = PageTop, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Palette.background).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(Modifier.widthIn(max = 480.dp).fillMaxSize()) {
            val height = maxHeight
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = height)
                    .padding(start = Space.l, top = top, end = Space.l, bottom = Space.m),
                content = content,
            )
        }
    }
}

/** The design's .end: pushed to the bottom. */
@Composable
internal fun ColumnScope.End(content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.weight(1f))
    Column(Modifier.fillMaxWidth().padding(top = Space.l), content = content)
}

@Composable
internal fun Title(text: String) = Text(text, Modifier.semantics { heading() }, style = Type.title)

/** Out to both edges of the page, past its side padding. */
internal fun Modifier.fullBleed() = layout { measurable, constraints ->
    val side = Space.l.roundToPx()
    val width = constraints.maxWidth + 2 * side
    val placed = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placed.height) { placed.place(-side, 0) }
}

@Composable
internal fun Icon(icon: Int, size: Dp, tint: Color, spoken: String? = null) =
    Icon(painterResource(icon), spoken, Modifier.size(size), tint)

/** The title of a screen, with the way back in front of it when there is one. */
@Composable
internal fun TopBar(title: String, back: (() -> Unit)?) {
    Row(
        // The arrow's ink, not its target, lines up with the page.
        Modifier.fillMaxWidth().heightIn(min = 48.dp).offset(x = if (back == null) 0.dp else (-16).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = back),
                contentAlignment = Alignment.Center,
            ) {
                Icon(R.drawable.ic_arrow_left, 24.dp, Palette.foreground, stringResource(R.string.back))
            }
        }
        Title(title)
    }
}

@Composable
internal fun Gap(height: Dp) = Spacer(Modifier.height(height))

@Composable
private fun PillButton(
    text: String,
    style: TextStyle,
    fill: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f).clip(Pill).background(fill)
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp).padding(horizontal = Space.m, vertical = Space.s),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = style, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun Cta(text: String, onClick: () -> Unit, enabled: Boolean = true) =
    PillButton(text, Type.medium.copy(color = Palette.background), Palette.foreground, onClick, enabled = enabled)

@Composable
internal fun Ghost(text: String, onClick: () -> Unit) =
    PillButton(text, Type.medium, Color.Transparent, onClick)

/** The design's .opt: one of a set of choices. */
@Composable
internal fun Option(title: String, sub: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Card)
            .background(if (selected) Palette.surface else Color.Transparent)
            .border(1.dp, if (selected) Palette.foreground else Palette.border, Card)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp).padding(Space.m),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(20.dp).border(
                if (selected) 6.dp else 2.dp, if (selected) Palette.foreground else Palette.radio, CircleShape,
            ),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.body)
            if (sub != null) Text(sub, style = Type.small)
        }
    }
}

@Composable
internal fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.divider))

/**
 * A row of the main screen. [first] has no line above it. [modifier] makes the whole row a control. A
 * [trailing] that is a touch target of its own takes less [padding], so that the row stays as high as the
 * others. When both do not fit beside each other, [trailing] goes below the title.
 */
@Composable
internal fun Line(
    title: String,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    padding: Dp = Space.m,
    trailing: @Composable () -> Unit,
) {
    if (!first) Divider()
    FlowRow(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = padding),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = Type.body)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { trailing() }
    }
}

/** At the end of a row that opens another screen. */
@Composable
internal fun Chevron() = Box(Modifier.offset(x = 5.dp)) { Icon(R.drawable.ic_chevron_right, 18.dp, Palette.muted) }

/** A button for a screen outside the app, which the arrow says. */
@Composable
internal fun Out(text: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(Pill).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.border(1.dp, Palette.radio, Pill).heightIn(min = 44.dp)
                .padding(horizontal = Space.m, vertical = Space.s),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, Modifier.weight(1f, fill = false), style = Type.medium)
            Icon(R.drawable.ic_arrow_up_right, 16.dp, Palette.foreground)
        }
    }
}

/** The design's .note. */
@Composable
internal fun Note(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.padding(top = Space.m).fillMaxWidth().background(Palette.surface, Card).padding(Space.m),
        content = content,
    )
}
