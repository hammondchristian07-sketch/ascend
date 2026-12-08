package com.ascend.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.data.*
import com.ascend.app.game.Engine
import java.time.LocalDate

@Composable
private fun DifficultyPick(value: Difficulty, onPick: (Difficulty) -> Unit) {
    Label("DIFFICULTY")
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Difficulty.entries.forEach { d -> Chip("${d.label} · ${d.xp}xp", value == d, Modifier.weight(1f)) { onPick(d) } }
    }
}

@Composable
private fun StatPick(value: Stat, onPick: (Stat) -> Unit) {
    Label("TRAINS")
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Stat.entries.forEach { st -> Chip(st.label, value == st, Modifier.weight(1f)) { onPick(st) } }
    }
}

@Composable
private fun EditorButtons(canSave: Boolean, isNew: Boolean, onDelete: () -> Unit, onCancel: () -> Unit, onSave: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!isNew) SysButton(if (confirm) "SURE?" else "DELETE", color = C.Red, filled = false) { if (confirm) onDelete() else confirm = true }
        Spacer(Modifier.weight(1f))
        SysButton("CANCEL", color = C.Muted, filled = false, onClick = onCancel)
        SysButton("SAVE", enabled = canSave, onClick = onSave)
    }
}

@Composable
fun DailyEditor(init: Daily, onSave: (Daily) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var d by remember { mutableStateOf(init) }
    val ctx = LocalContext.current
    SysDialog(if (init.id == 0L) "NEW DAILY" else "EDIT DAILY", onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(d.name, { d = d.copy(name = it) }, "Quest name")
            Column { DifficultyPick(d.difficulty) { d = d.copy(difficulty = it) } }
            Column { StatPick(d.stat) { d = d.copy(stat = it) } }
            Column {
                Label("REPEATS ON")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, l ->
                        val day = i + 1
                        Chip(l, day in d.days, Modifier.weight(1f)) {
                            val nd = if (day in d.days) d.days - day else d.days + day
                            if (nd.isNotEmpty()) d = d.copy(days = nd)
                        }
                    }
                }
            }
            Column {
                Label("REMINDER")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(d.reminder?.let { fmtTime(it) } ?: "Set a time", d.reminder != null, Modifier.weight(1f)) {
                        val m = d.reminder ?: (9 * 60)
                        TimePickerDialog(ctx, { _, h, min -> d = d.copy(reminder = h * 60 + min) }, m / 60, m % 60, false).show()
                    }
                    if (d.reminder != null) Chip("None", false) { d = d.copy(reminder = null) }
                }
            }
        }
        EditorButtons(d.name.isNotBlank(), init.id == 0L, onDelete, onDismiss) { onSave(d.copy(name = d.name.trim())) }
    }
}

@Composable
fun HabitEditor(init: Habit, onSave: (Habit) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var h by remember { mutableStateOf(init) }
    SysDialog(if (init.id == 0L) "NEW HABIT" else "EDIT HABIT", onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(h.name, { h = h.copy(name = it) }, "Habit")
            Column {
                Label("BUTTONS")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("+ Good rep", h.good, Modifier.weight(1f)) { if (!h.good || h.bad) h = h.copy(good = !h.good) }
                    Chip("− Slip", h.bad, Modifier.weight(1f), color = C.Red) { if (!h.bad || h.good) h = h.copy(bad = !h.bad) }
                }
            }
            Column { DifficultyPick(h.difficulty) { h = h.copy(difficulty = it) } }
            Column { StatPick(h.stat) { h = h.copy(stat = it) } }
        }
        EditorButtons(h.name.isNotBlank(), init.id == 0L, onDelete, onDismiss) { onSave(h.copy(name = h.name.trim())) }
    }
}

@Composable
fun TodoEditor(init: Todo, onSave: (Todo) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var t by remember { mutableStateOf(init) }
    val ctx = LocalContext.current
    SysDialog(if (init.id == 0L) "NEW TO-DO" else "EDIT TO-DO", onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(t.name, { t = t.copy(name = it) }, "Task")
            Column { DifficultyPick(t.difficulty) { t = t.copy(difficulty = it) } }
            Column { StatPick(t.stat) { t = t.copy(stat = it) } }
            Column {
                Label("DUE")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(t.dueDay?.let { fmtDay(it) } ?: "No due date", t.dueDay != null, Modifier.weight(1f)) {
                        val d = LocalDate.ofEpochDay(t.dueDay ?: Engine.today())
                        DatePickerDialog(ctx, { _, y, mo, day -> t = t.copy(dueDay = LocalDate.of(y, mo + 1, day).toEpochDay()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }
                    if (t.dueDay != null) Chip("None", false) { t = t.copy(dueDay = null) }
                }
            }
        }
        EditorButtons(t.name.isNotBlank(), init.id == 0L, onDelete, onDismiss) { onSave(t.copy(name = t.name.trim())) }
    }
}

@Composable
fun RewardEditor(init: Reward, onSave: (Reward) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(init.name) }
    var price by remember { mutableStateOf(if (init.price > 0) init.price.toString() else "") }
    SysDialog(if (init.id == 0L) "NEW REWARD" else "EDIT REWARD", onDismiss, tone = C.Gold) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(name, { name = it }, "Reward")
            Field(price, { v -> price = v.filter { it.isDigit() }.take(6) }, "Price in gold", number = true)
            Body("Treat yourself with things you actually want. Price them so they take some effort.", 12.sp, C.Muted)
        }
        val p = price.toIntOrNull() ?: 0
        EditorButtons(name.isNotBlank() && p > 0, init.id == 0L, onDelete, onDismiss) { onSave(init.copy(name = name.trim(), price = p)) }
    }
}
