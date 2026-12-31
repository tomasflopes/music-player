package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val DialogShape = RoundedCornerShape(24.dp)

/** The one dialog. A [destructive] one has no orange: its button is in the error colours and names the action. */
@Composable
fun AppDialog(
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    title: String? = null,
    text: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    field: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val body: (@Composable () -> Unit)? =
        field ?: text?.let { { Text(it, style = MaterialTheme.typography.bodyLarge) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = colors.surfaceContainerHigh,
        title = title?.let { { Text(it, style = MaterialTheme.typography.titleLarge) } },
        text = body,
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = enabled,
                colors =
                    if (destructive) {
                        ButtonDefaults.buttonColors(
                            containerColor = colors.errorContainer,
                            contentColor = colors.onErrorContainer,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
            ) { Text("Cancel") }
        },
    )
}

/** A filled field without an outline. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
    placeholder: String? = null,
    suffix: String? = null,
    error: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    TextField(
        value = field.copy(text = value),
        onValueChange = {
            field = it
            if (it.text != value) onValueChange(it.text)
        },
        modifier = modifier,
        enabled = enabled,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        // Not `suffix`: that one hides while the label rests in the field.
        trailingIcon = suffix?.let { { Text(it, Modifier.padding(end = Spacing.s)) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                errorContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                errorIndicatorColor = Color.Transparent,
            ),
    )
}
