package com.weatherglyph.toy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val Card = RoundedCornerShape(20.dp)
private val Pill = RoundedCornerShape(28.dp)

/** The smallest touch target. */
private val Target = 48.dp

/** The design's 24 below its mock status bar; the real one is the inset. */
private val PageTop = 24.dp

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
                    .padding(start = 20.dp, top = top, end = 20.dp, bottom = 20.dp),
                content = content,
            )
        }
    }
}

/** The design's .end: pushed to the bottom. */
@Composable
internal fun ColumnScope.End(content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.weight(1f))
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), content = content)
}

@Composable
internal fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = Type.title)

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
            .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = style, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun Cta(text: String, onClick: () -> Unit, enabled: Boolean = true) =
    PillButton(text, Type.bold.copy(color = Palette.background), Palette.foreground, onClick, enabled = enabled)

@Composable
internal fun Ghost(text: String, onClick: () -> Unit) =
    PillButton(text, Type.medium, Color.Transparent, onClick, Modifier.padding(top = 4.dp))

/** The design's .small, with a touch target of at least 48. */
@Composable
internal fun SmallButton(text: String, onClick: () -> Unit, label: String = text) {
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(Pill)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.clip(Pill).background(Palette.foreground).heightIn(min = 44.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, style = Type.smallButton.copy(color = Palette.background))
        }
    }
}

/** A text button without a fill, for "Settings" on Home. */
@Composable
internal fun TextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(Pill)
            .clickable(role = Role.Button, onClick = onClick).padding(start = 12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(text, style = Type.smallButton)
    }
}

/**
 * A title with a control beside it, centred on the title's first line. For a [Page] with [headerTop], so
 * that the title is where it is on the other screens although the control is taller than its line.
 */
@Composable
internal fun Header(title: String, control: @Composable (Modifier) -> Unit) {
    val line = titleLine()
    Row(verticalAlignment = Alignment.Top) {
        Title(title, Modifier.weight(1f).padding(top = ((Target - line) / 2).coerceAtLeast(0.dp)))
        control(Modifier.padding(top = ((line - Target) / 2).coerceAtLeast(0.dp)))
    }
}

@Composable
internal fun headerTop() = PageTop - ((Target - titleLine()) / 2).coerceAtLeast(0.dp)

/** Android enlarges large text less than small text, and a line grows along with the text in it. */
@Composable
private fun titleLine() = with(LocalDensity.current) {
    Type.title.fontSize.toDp() * (Type.title.lineHeight.value / Type.title.fontSize.value)
}

/** The design's .opt: one of a set of choices. */
@Composable
internal fun Option(title: String, sub: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(Card)
            .background(if (selected) Palette.surface else Color.Transparent)
            .border(1.dp, if (selected) Palette.foreground else Palette.border, Card)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(17.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(24.dp, 20.dp)) {
            Box(
                Modifier.size(20.dp).border(
                    if (selected) 6.dp else 2.dp, if (selected) Palette.foreground else Palette.radio, CircleShape,
                ),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.medium)
            if (sub != null) Text(sub, style = Type.small)
        }
    }
}

/** The design's .row. [first] has no line above it. [modifier] makes the whole row a control. */
@Composable
internal fun Line(
    title: String,
    first: Boolean = false,
    sub: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.divider))
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.medium)
            if (sub != null) Text(sub, style = Type.small)
        }
        trailing()
    }
}

/** A value at the end of a row. A long city name wraps instead of pushing the title away. */
@Composable
internal fun Value(text: String) =
    Text(text, Modifier.widthIn(max = 160.dp), style = Type.body.copy(color = Palette.muted), textAlign = TextAlign.End)

/** A row that is a switch, drawn like the design's .sw. */
@Composable
internal fun SwitchLine(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Line(title, sub = sub, modifier = Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange)) {
        Box(
            Modifier.size(48.dp, 28.dp).clip(RoundedCornerShape(16.dp))
                .background(if (on) Palette.foreground else Palette.border).padding(4.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(20.dp).background(if (on) Palette.background else Palette.muted, CircleShape))
        }
    }
}

/** The design's .note. */
@Composable
internal fun Note(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.padding(top = 20.dp).fillMaxWidth().background(Palette.surface, Card).padding(16.dp),
        content = content,
    )
}
