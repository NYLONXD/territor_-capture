package com.genoma.territoryconqueror.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/** Plays the UI click sound. Provided at the app root so every button sounds the same. */
val LocalClickSound = staticCompositionLocalOf<() -> Unit> { {} }

private val ButtonShape = RoundedCornerShape(16.dp)

private class ButtonFeedback(val scale: Float, val focused: Boolean, val hovered: Boolean)

/**
 * The custom buttons turn off the ripple, and with it the focus and hover highlights it would draw,
 * so they show their own: a slight shrink while pressed, a ring while focused from a keyboard or
 * gamepad, and a light wash while a mouse is over them.
 */
@Composable
private fun buttonFeedback(interaction: MutableInteractionSource): ButtonFeedback {
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, animationSpec = tween(120), label = "press")
    return ButtonFeedback(scale, focused, hovered)
}

/**
 * A ring in [color] a little outside [shape] while [focused]. Apply it before the clip, which would
 * cut it off.
 */
internal fun Modifier.focusRing(focused: Boolean, shape: Shape, color: Color): Modifier =
    if (!focused) {
        this
    } else {
        drawBehind {
            val width = 2.dp.toPx()
            val inset = 3.dp.toPx() + width / 2 // a 3dp gap between the button and the ring
            val outline = shape.createOutline(Size(size.width + inset * 2, size.height + inset * 2), layoutDirection, this)
            translate(-inset, -inset) { drawOutline(outline, color, style = Stroke(width)) }
        }
    }

/** A light wash in the theme's [tint] while a mouse is over the button. */
internal fun Modifier.hoverWash(hovered: Boolean, tint: Color): Modifier =
    if (hovered) background(tint.copy(alpha = 0.1f)) else this

/**
 * Makes a card, chip or tile tappable the way the game's buttons are: click sound, a focus ring
 * for keyboards and gamepads, and a hover wash. Pass [selected] for one choice among several (read
 * out as selected / not selected); leave it null for a plain button.
 */
@Composable
fun Modifier.gameClickable(
    shape: Shape,
    role: Role = Role.Button,
    selected: Boolean? = null,
    onClick: () -> Unit,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val click = LocalClickSound.current
    val styled = this
        .focusRing(focused, shape, TcColors.TextPrimary)
        .clip(shape)
        .hoverWash(hovered, TcColors.Tint)
    val action = { click(); onClick() }
    return if (selected != null) {
        styled.selectable(selected = selected, interactionSource = interaction, indication = null, role = role, onClick = action)
    } else {
        styled.clickable(interactionSource = interaction, indication = null, role = role, onClick = action)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = TcColors.Accent,
    glyph: Glyph? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val feedback = buttonFeedback(interaction)
    val click = LocalClickSound.current
    val content = TcColors.contentOn(color) // dark or white text, whichever reads better on [color]
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = feedback.scale; scaleY = feedback.scale }
            .alpha(if (enabled) 1f else 0.35f)
            .heightIn(min = 52.dp)
            .focusRing(feedback.focused, ButtonShape, TcColors.TextPrimary)
            .clip(ButtonShape)
            .background(color)
            .hoverWash(feedback.hovered, TcColors.Tint)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = enabled) {
                click()
                onClick()
            }
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (glyph != null) {
                GlyphIcon(glyph, content, size = 18.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = TcType.Button, color = content)
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val feedback = buttonFeedback(interaction)
    val click = LocalClickSound.current
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = feedback.scale; scaleY = feedback.scale }
            .alpha(if (enabled) 1f else 0.4f)
            .heightIn(min = 48.dp)
            .focusRing(feedback.focused, ButtonShape, TcColors.TextPrimary)
            .clip(ButtonShape)
            .background(TcColors.Tint.copy(alpha = 0.04f))
            .hoverWash(feedback.hovered, TcColors.Tint)
            .border(1.dp, TcColors.StrokeStrong, ButtonShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = enabled) {
                click()
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (glyph != null) {
                GlyphIcon(glyph, TcColors.TextPrimary, size = 18.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = TcType.Button, color = TcColors.TextPrimary)
        }
    }
}

@Composable
fun CircleIconButton(
    glyph: Glyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val feedback = buttonFeedback(interaction)
    val click = LocalClickSound.current
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = feedback.scale; scaleY = feedback.scale }
            .size(size)
            .focusRing(feedback.focused, CircleShape, TcColors.TextPrimary)
            .clip(CircleShape)
            .background(TcColors.Tint.copy(alpha = 0.06f))
            .hoverWash(feedback.hovered, TcColors.Tint)
            .border(1.dp, TcColors.StrokeStrong, CircleShape)
            // The button's name, which the glyph alone does not give a screen reader.
            .semantics { this.contentDescription = contentDescription }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                click()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, TcColors.TextPrimary, size = size * 0.42f)
    }
}

/** Raised surface used for cards, dialogs and settings groups. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(TcColors.SurfaceRaised)
            .border(1.dp, TcColors.Stroke, shape)
            .padding(padding),
        content = content,
    )
}

/**
 * Small capitals over a group of content. Marked as a heading so screen-reader users can jump from
 * section to section; pass `heading = false` when it only captions one field.
 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = TcColors.TextMuted, heading: Boolean = true) {
    Text(
        text.uppercase(),
        style = TcType.Label,
        color = color,
        modifier = if (heading) modifier.semantics { heading() } else modifier,
    )
}

/**
 * A number with a small caption. Both shrink to fit (down to a floor) so long values and labels
 * such as "TAKEDOWNS" stay whole in narrow tiles instead of being clipped.
 */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, accent: Color = TcColors.TextPrimary) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(TcColors.Tint.copy(alpha = 0.035f))
            .border(1.dp, TcColors.Stroke, shape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        BasicText(
            value,
            style = TcType.Number.copy(fontSize = TcType.Title.fontSize, color = accent),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = TcType.Title.fontSize, stepSize = 1.sp),
        )
        Spacer(Modifier.height(2.dp))
        BasicText(
            label.uppercase(),
            style = TcType.Label.copy(letterSpacing = 1.2.sp, color = TcColors.TextMuted),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 10.sp, stepSize = 0.5.sp),
        )
    }
}

/** A row of mutually exclusive options. */
@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    val click = LocalClickSound.current
    val selectedColor = TcColors.Accent
    val selectedText = TcColors.contentOn(selectedColor)
    val idleText = TcColors.TextSecondary
    Row(
        modifier = modifier
            .clip(shape)
            .background(TcColors.Tint.copy(alpha = 0.04f))
            .border(1.dp, TcColors.Stroke, shape)
            .selectableGroup()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (option in options) {
            val isSelected = option == selected
            val background by animateColorAsState(if (isSelected) selectedColor else Color.Transparent, label = "segment")
            val textColor by animateColorAsState(if (isSelected) selectedText else idleText, label = "segmentText")
            val interaction = remember { MutableInteractionSource() }
            // The tap target is the control's full 48dp height; the pill is drawn 4dp inside it.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected = isSelected, interactionSource = interaction, indication = null, role = Role.RadioButton) {
                        if (!isSelected) {
                            click()
                            onSelect(option)
                        }
                    }
                    .padding(vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(background)
                        .indication(interaction, LocalIndication.current)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label(option), style = TcType.BodyStrong, color = textColor, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun SettingSwitchRow(title: String, subtitle: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val click = LocalClickSound.current
    // The whole row is one switch: screen readers read the title, subtitle and on/off state together,
    // and the Switch below only shows the state.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch) {
                click()
                onCheckedChange(it)
            }
            .padding(vertical = 8.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = TcType.BodyStrong, color = TcColors.TextPrimary)
            if (subtitle != null) Text(subtitle, style = TcType.Small, color = TcColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = TcColors.Accent,
                uncheckedThumbColor = TcColors.TextSecondary,
                uncheckedTrackColor = TcColors.Tint.copy(alpha = 0.06f),
                uncheckedBorderColor = TcColors.StrokeStrong,
            ),
        )
    }
}

/**
 * Volume slider. It keeps a local value while dragging (calling [onPreview] for live feedback) and
 * calls [onCommit] once when released, so storage is written once rather than on every frame.
 */
@Composable
fun SettingSliderRow(
    title: String,
    value: Float,
    enabled: Boolean,
    onPreview: (Float) -> Unit,
    onCommit: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f).padding(vertical = 4.dp)) {
        // Screen readers get the name and value from the slider itself, so this row is for the eyes only.
        Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = TcType.BodyStrong, color = TcColors.TextPrimary, modifier = Modifier.weight(1f))
            Text("${(local * 100).toInt()}%", style = TcType.Number, color = TcColors.TextSecondary)
        }
        Slider(
            value = local,
            // Lands on an unfocusable child of the slider's node, which TalkBack reads with the value.
            modifier = Modifier.semantics { contentDescription = title },
            onValueChange = {
                local = it
                onPreview(it)
            },
            onValueChangeFinished = { onCommit(local) },
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = TcColors.Accent,
                activeTrackColor = TcColors.Accent,
                inactiveTrackColor = TcColors.Tint.copy(alpha = 0.08f),
                disabledThumbColor = TcColors.TextMuted,
                disabledActiveTrackColor = TcColors.TextMuted,
            ),
        )
    }
}
