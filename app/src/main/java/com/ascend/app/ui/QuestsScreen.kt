package com.ascend.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.GameViewModel
import com.ascend.app.data.*
import com.ascend.app.game.Engine
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class QTab(val label: String) { DAILIES("DAILIES"), HABITS("HABITS"), TODOS("TO-DOS") }

fun fmtTime(m: Int) = "%d:%02d".format(m / 60, m % 60)
fun fmtDay(d: Long): String {
    val t = Engine.today()
    return when (d) {
        t -> "today"
        t + 1 -> "tomorrow"
        else -> LocalDate.ofEpochDay(d).format(DateTimeFormatter.ofPattern("EEE MMM d"))
    }
}

private fun daysText(days: Set<Int>): String = when {
    days.size == 7 -> "daily"
    days == setOf(1, 2, 3, 4, 5) -> "weekdays"
    days == setOf(6, 7) -> "weekends"
    else -> days.sorted().joinToString(" ") { listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")[it - 1] }
}

@Composable
fun QuestsScreen(s: GameState, vm: GameViewModel) {
    var tab by rememberSaveable { mutableStateOf(QTab.DAILIES) }
    var editDaily by remember { mutableStateOf<Daily?>(null) }
    var editHabit by remember { mutableStateOf<Habit?>(null) }
    var editTodo by remember { mutableStateOf<Todo?>(null) }
    var weighing by remember { mutableStateOf(false) }
    val today = Engine.today()

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("QUESTS")
            Spacer(Modifier.weight(1f))
            SmallButton("+ NEW") {
                when (tab) {
                    QTab.DAILIES -> editDaily = Daily(0, "")
                    QTab.HABITS -> editHabit = Habit(0, "")
                    QTab.TODOS -> editTodo = Todo(0, "")
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row {
            QTab.entries.forEach { t -> Chip(t.label, tab == t, Modifier.weight(1f)) { tab = t } }
        }
        Spacer(Modifier.height(12.dp))

        when (tab) {
            QTab.DAILIES -> {
                val due = s.dailies.filter { Engine.isDue(it, today) }
                val rest = s.dailies.filter { !Engine.isDue(it, today) }
                Body("${due.count { it.doneDay == today }} of ${due.size} cleared today · Miss one and you take damage at midnight", 12.sp, C.Muted)
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (s.dailies.isEmpty()) item { Empty("No dailies yet. Tap + NEW to add a habit you want to do every day.") }
                    items(due, key = { it.id }) { d ->
                        DailyRow(d, d.doneDay == today, true, {
                            if (d.kind == "weigh_in" && d.doneDay != today) weighing = true else vm.toggleDaily(d.id)
                        }) { editDaily = d }
                    }
                    if (rest.isNotEmpty()) item { Label("NOT DUE TODAY", Modifier.padding(top = 8.dp)) }
                    items(rest, key = { it.id }) { d -> DailyRow(d, false, false, {}) { editDaily = d } }
                }
            }
            QTab.HABITS -> {
                Body("Tap + for a good rep, − when you slip (costs HP)", 12.sp, C.Muted)
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (s.habits.isEmpty()) item { Empty("No habits yet. Add good ones to build and bad ones to break.") }
                    items(s.habits, key = { it.id }) { h ->
                        SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (h.good) SquareButton("+", C.Cyan) { vm.habitPlus(h.id) } else Spacer(Modifier.width(44.dp))
                                Column(Modifier.weight(1f).clickable { editHabit = h }.padding(vertical = 4.dp)) {
                                    Body(h.name, 14.sp, weight = FontWeight.SemiBold)
                                    val meta = buildList {
                                        if (!h.good) add("Bad habit")
                                        if (h.good) add("+${h.plus}")
                                        if (h.bad) add("−${h.minus}")
                                        add(h.stat.label)
                                    }.joinToString(" · ")
                                    Body(meta, 11.sp, C.Muted)
                                }
                                if (h.bad) SquareButton("−", C.Red) { vm.habitMinus(h.id) } else Spacer(Modifier.width(44.dp))
                            }
                        }
                    }
                }
            }
            QTab.TODOS -> {
                val open = s.todos.filter { !it.done }.sortedBy { it.dueDay ?: Long.MAX_VALUE }
                val done = s.todos.filter { it.done }
                Body("One-time quests. Clear them for XP.", 12.sp, C.Muted)
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (open.isEmpty()) item { Empty("Nothing open. Add a one-off task like booking a checkup.") }
                    items(open, key = { it.id }) { t ->
                        SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CheckSquare(false) { vm.completeTodo(t.id) }
                                Column(Modifier.weight(1f).clickable { editTodo = t }.padding(vertical = 6.dp)) {
                                    Body(t.name, 14.sp, weight = FontWeight.SemiBold)
                                    val overdue = t.dueDay != null && t.dueDay < today
                                    Body(
                                        listOfNotNull(t.difficulty.label, t.stat.label, t.dueDay?.let { "due ${fmtDay(it)}" }).joinToString(" · "),
                                        11.sp, if (overdue) C.Red else C.Muted,
                                    )
                                }
                                Hd("+${t.difficulty.xp} XP", 13.sp, C.Cyan)
                            }
                        }
                    }
                    if (done.isNotEmpty()) item {
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Label("CLEARED (${done.size})")
                            Spacer(Modifier.weight(1f))
                            SmallButton("CLEAR LIST", C.Muted) { vm.clearDoneTodos() }
                        }
                    }
                    items(done.takeLast(10).reversed(), key = { it.id }) { t ->
                        Body("✓ ${t.name}", 13.sp, C.Muted, Modifier.alpha(0.7f).padding(vertical = 4.dp))
                    }
                }
            }
        }
    }

    if (weighing) WeighInDialog(s, onSave = { vm.logWeight(it); weighing = false }) { weighing = false }
    editDaily?.let { DailyEditor(it, onSave = { d -> vm.saveDaily(d); editDaily = null }, onDelete = { vm.deleteDaily(it.id); editDaily = null }) { editDaily = null } }
    editHabit?.let { HabitEditor(it, onSave = { h -> vm.saveHabit(h); editHabit = null }, onDelete = { vm.deleteHabit(it.id); editHabit = null }) { editHabit = null } }
    editTodo?.let { TodoEditor(it, onSave = { t -> vm.saveTodo(t); editTodo = null }, onDelete = { vm.deleteTodo(it.id); editTodo = null }) { editTodo = null } }
}

@Composable
private fun DailyRow(d: Daily, done: Boolean, due: Boolean, onCheck: () -> Unit, onEdit: () -> Unit) {
    SysWindow(Modifier.fillMaxWidth().alpha(if (done || !due) 0.55f else 1f), padding = PaddingValues(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (due) CheckSquare(done, onCheck) else Spacer(Modifier.width(44.dp))
            Column(Modifier.weight(1f).clickable(onClick = onEdit).padding(vertical = 6.dp)) {
                Body(d.name, 14.sp, weight = FontWeight.SemiBold)
                Body(
                    listOfNotNull(d.difficulty.label, d.stat.label, daysText(d.days), d.reminder?.let { "reminder ${fmtTime(it)}" }).joinToString(" · "),
                    11.sp, C.Muted,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Hd("${d.streak}", 15.sp, C.Gold)
                Body("streak", 10.sp, C.Muted)
            }
        }
    }
}

@Composable
fun Empty(text: String) {
    SysWindow(Modifier.fillMaxWidth(), border = C.Hair) { Body(text, 13.sp, C.Muted) }
}
