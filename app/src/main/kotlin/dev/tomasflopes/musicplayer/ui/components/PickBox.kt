package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private val BoxSize = 24.dp
private val IconSize = 18.dp
private val BorderWidth = 2.dp

/** The band behind a picked row. */
@Composable
fun Modifier.pickedBackground(picked: Boolean): Modifier =
    if (picked) background(MaterialTheme.colorScheme.surfaceContainerHigh) else this

/** The check mark of a row that can be picked: an orange rounded square once it is. */
@Composable
fun PickBox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(BoxSize).then(
                if (checked) {
                    Modifier.background(colors.primary, shape)
                } else {
                    Modifier.border(BorderWidth, colors.onSurfaceVariant, shape)
                },
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(Icons.Default.Check, contentDescription = null, Modifier.size(IconSize), tint = colors.onPrimary)
            }
        }
    }
}
