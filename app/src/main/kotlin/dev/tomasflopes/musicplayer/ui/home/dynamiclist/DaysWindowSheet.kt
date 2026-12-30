package dev.tomasflopes.musicplayer.ui.home.dynamiclist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import dev.tomasflopes.musicplayer.ui.components.AppSheet
import dev.tomasflopes.musicplayer.ui.components.AppTextField
import dev.tomasflopes.musicplayer.ui.components.PillChip
import dev.tomasflopes.musicplayer.ui.components.SheetHeading
import dev.tomasflopes.musicplayer.ui.theme.Spacing

/** How the window is named, in Settings and on the list: "Last 20 days". */
internal fun daysLabel(days: Int): String = if (days == 1) "Last day" else "Last $days days"

/** "Apply" has nothing to apply while the custom field is empty. */
internal fun canApplyDays(custom: String): Boolean = custom.isNotBlank()

/**
 * The quick options plus a custom number. [onQuickOption] and [onCustom] return whether the value was applied;
 * the sheet closes itself only then, so a rejected custom value stays open with its error.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DaysWindowSheet(
    window: DaysWindow,
    onQuickOption: (Int) -> Boolean,
    onCustom: (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var custom by rememberSaveable { mutableStateOf("") }
    AppSheet(onDismiss) {
        SheetHeading("Recently added window", "Show songs added in the last")
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xxs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                window.quickOptions.forEach { days ->
                    PillChip(days == window.days, { if (onQuickOption(days)) onDismiss() }, "$days days")
                }
            }
            AppTextField(
                value = custom,
                onValueChange = { custom = it },
                label = "Custom number of days",
                suffix = "days",
                error = window.error?.message(window.range),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { if (onCustom(custom)) onDismiss() },
                enabled = canApplyDays(custom),
                modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.xxl),
            ) { Text("Apply") }
        }
    }
}

private fun DaysError.message(range: IntRange): String =
    when (this) {
        DaysError.NOT_A_NUMBER -> "Enter a whole number of days."
        DaysError.OUT_OF_RANGE -> "Enter a number from ${range.first} to ${range.last}."
    }
