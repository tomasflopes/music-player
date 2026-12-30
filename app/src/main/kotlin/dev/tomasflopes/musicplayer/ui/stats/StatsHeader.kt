package dev.tomasflopes.musicplayer.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodKind
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val TouchTarget = 48.dp

/** "Stats" with the Month / Year switch, and the stepper over the periods; a tap on the name lists them all. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StatsHeader(
    period: StatsPeriod,
    periods: List<StatsPeriod>,
    currentYear: Int,
    onShow: (StatsPeriod) -> Unit,
    onSwitch: (PeriodKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    var listing by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(
                "Stats",
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() },
            )
            KindSwitch(period.kind, onSwitch)
        }
        Stepper(period, periods, currentYear, onShow, onList = { listing = true })
    }
    if (listing) {
        ModalBottomSheet(onDismissRequest = { listing = false }) {
            LazyColumn {
                items(periods, key = { it.key }) { choice ->
                    Text(
                        periodName(choice, currentYear),
                        style = MaterialTheme.typography.titleLarge,
                        color =
                            if (choice == period) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(selected = choice == period) {
                                    onShow(choice)
                                    listing = false
                                }.heightIn(min = TouchTarget)
                                .padding(horizontal = Spacing.l, vertical = Spacing.s),
                    )
                }
            }
        }
    }
}

@Composable
private fun Stepper(
    period: StatsPeriod,
    periods: List<StatsPeriod>,
    currentYear: Int,
    onShow: (StatsPeriod) -> Unit,
    onList: () -> Unit,
) {
    // Pulled left so the arrow, not its touch target, lines up with the title.
    Row(Modifier.padding(top = Spacing.xxs).offset(x = -Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Step(StatsStepper.older(period, periods), Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Earlier", onShow)
        Text(
            periodName(period, currentYear),
            style = MaterialTheme.typography.titleLarge,
            modifier =
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = "Choose a period", onClick = onList)
                    .heightIn(min = TouchTarget)
                    .wrapContentHeight()
                    .padding(horizontal = Spacing.xxs),
        )
        Step(StatsStepper.newer(period, periods), Icons.AutoMirrored.Filled.KeyboardArrowRight, "Later", onShow)
    }
}

@Composable
private fun Step(
    to: StatsPeriod?,
    icon: ImageVector,
    label: String,
    onShow: (StatsPeriod) -> Unit,
) {
    IconButton(onClick = { to?.let(onShow) }, enabled = to != null) { Icon(icon, contentDescription = label) }
}

@Composable
private fun KindSwitch(
    selected: PeriodKind,
    onSwitch: (PeriodKind) -> Unit,
) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(Spacing.xxxs)
            .selectableGroup(),
    ) {
        PeriodKind.entries.forEach { kind ->
            val on = kind == selected
            Text(
                if (kind == PeriodKind.MONTH) "Month" else "Year",
                style = MaterialTheme.typography.labelLarge,
                color =
                    if (on) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .selectable(selected = on, role = Role.Tab) { onSwitch(kind) }
                        .heightIn(min = TouchTarget)
                        .wrapContentHeight()
                        .padding(horizontal = Spacing.s),
            )
        }
    }
}
