package com.layfate.tinybit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.layfate.tinybit.ui.theme.Tiny

/** Pixel-style dialog with one text field (up to [maxLength] characters), Cancel and Save. */
@Composable
fun PixelTextDialog(
    title: String,
    initial: String,
    maxLength: Int,
    placeholder: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Dialog(onDismissRequest = onDismiss) {
        PixelPanel(Modifier.fillMaxWidth(), color = Tiny.Surface, border = Tiny.Line, padding = 18.dp) {
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Tiny.Text)
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = text,
                    onValueChange = { if (it.text.length <= maxLength && '\n' !in it.text) text = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(color = Tiny.Text),
                    cursorBrush = SolidColor(Tiny.Lime),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(text.text) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = title },
                    decorationBox = { field ->
                        Box(
                            Modifier.fillMaxWidth().clip(PixelShapeSmall).background(Tiny.BgDeep)
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                        ) {
                            if (text.text.isEmpty()) {
                                Text(placeholder, style = MaterialTheme.typography.titleMedium, color = Tiny.Idle)
                            }
                            field()
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${text.text.length} / $maxLength",
                    style = MaterialTheme.typography.bodySmall, color = Tiny.Muted,
                    modifier = Modifier.align(Alignment.End),
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PixelButton(
                        "Cancel", onDismiss, Modifier.weight(1f),
                        color = Tiny.Surface2, contentColor = Tiny.Text, shadow = Tiny.LineDark,
                    )
                    PixelButton("Save", { onSave(text.text) }, Modifier.weight(1f))
                }
            }
        }
    }
}
