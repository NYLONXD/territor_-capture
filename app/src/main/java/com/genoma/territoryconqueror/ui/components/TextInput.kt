package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import java.util.Locale

/**
 * A single-line text field in the game's style: a caption above a dark rounded box whose border
 * lights up while focused. The caption is drawn inside the field, so a screen reader reads it as
 * the field's name and tapping it puts the cursor in the box.
 */
@Composable
fun TextInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    textStyle: TextStyle = TcType.Body,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    /** Runs on the keyboard's action key, before its usual action (Next moves on, Done closes the keyboard). */
    onImeAction: () -> Unit = {},
    /** How the text is drawn, e.g. in capitals. Prefer this to rewriting the text as it is typed. */
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle.copy(color = TcColors.TextPrimary),
        cursorBrush = SolidColor(TcColors.Accent),
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        // A handler here replaces the keyboard's own action, so run that too.
        keyboardActions = KeyboardActions(onAny = {
            onImeAction()
            defaultKeyboardAction(imeAction)
        }),
        visualTransformation = visualTransformation,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Column {
                SectionLabel(label, heading = false)
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(TcColors.Background.copy(alpha = 0.6f), shape)
                        .border(1.dp, if (focused) TcColors.Accent else TcColors.StrokeStrong, shape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, style = textStyle, color = TcColors.TextMuted)
                    }
                    inner()
                }
            }
        },
    )
}

/**
 * Draws the text in capitals without changing it. Rewriting the text itself on every keystroke
 * fights the keyboard's composing word, and fast typists lose letters.
 */
object UppercaseTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        // Only ASCII letters and digits reach this field, and their capitals have the same length,
        // so offsets map one to one.
        TransformedText(AnnotatedString(text.text.uppercase(Locale.ROOT)), OffsetMapping.Identity)
}
