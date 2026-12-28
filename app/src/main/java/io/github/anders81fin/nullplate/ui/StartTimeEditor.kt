package io.github.anders81fin.nullplate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.anders81fin.nullplate.domain.formatHm
import io.github.anders81fin.nullplate.domain.startCandidates
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")
private val DAY = DateTimeFormatter.ofPattern("d.M.")

/** "today 14:05", "yesterday 21:30", "3.10. 08:00". */
fun startLabel(epoch: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val then = Instant.ofEpochSecond(epoch).atZone(zone)
    val today: LocalDate = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val day = when (then.toLocalDate()) {
        today -> "today"
        today.minusDays(1) -> "yesterday"
        else -> DAY.format(then)
    }
    return "$day ${CLOCK.format(then)}"
}

/**
 * Asks for the clock time the fast really began. A time alone is ambiguous, so
 * the moment it stands for is shown before saving, and the arrows step a day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartTimeDialog(
    startedAt: Long,
    lastEnd: Long,
    now: Long,
    onSave: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val initial = remember { Instant.ofEpochSecond(startedAt).atZone(zone).toLocalTime() }
    val picker = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = true,
    )
    val time = LocalTime.of(picker.hour, picker.minute)
    // How many days the arrows have stepped from the default; a new time resets it.
    var shift by rememberSaveable(picker.hour, picker.minute) { mutableIntStateOf(0) }
    val options = startCandidates(time, startedAt, lastEnd, now, zone)
    val index = options.pick + shift
    val draft = options.candidates.getOrNull(index)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start time") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TimeInput(state = picker)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val steppable = draft != null && options.candidates.size > 1
                    if (steppable) {
                        TextButton(
                            onClick = { shift-- },
                            enabled = index > 0,
                            modifier = Modifier.semantics { contentDescription = "Earlier day" },
                        ) { Text("‹") }
                    }
                    Text(
                        text = if (draft == null) {
                            "Enter a past time, after your last fast ended."
                        } else {
                            "→ ${startLabel(draft, now, zone)} · ${formatHm((now - draft) / 3600.0)} fasted"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    if (steppable) {
                        TextButton(
                            onClick = { shift++ },
                            enabled = index < options.candidates.lastIndex,
                            modifier = Modifier.semantics { contentDescription = "Later day" },
                        ) { Text("›") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { draft?.let(onSave) }, enabled = draft != null) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
