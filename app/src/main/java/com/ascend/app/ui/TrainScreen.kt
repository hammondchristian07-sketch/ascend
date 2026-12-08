package com.ascend.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.GameViewModel
import com.ascend.app.data.*
import com.ascend.app.game.Engine
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainScreen(s: GameState, vm: GameViewModel) {
    var type by rememberSaveable { mutableStateOf(WorkoutType.STRENGTH) }
    var minutes by rememberSaveable { mutableStateOf(30) }
    var intensity by rememberSaveable { mutableStateOf(Intensity.MODERATE) }
    var note by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf<Workout?>(null) }

    val p = s.player
    val xp = Engine.workoutXp(p, type, minutes, intensity)
    val gold = Engine.goldFor(p, xp)
    val today = Engine.today()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("TRAINING LOG")

        SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
            Label("TYPE")
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WorkoutType.entries.forEach { t -> Chip(t.label, t == type) { type = t } }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Label("MINUTES")
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.height(44.dp).border(1.dp, C.Line), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clickable { minutes = (minutes - 5).coerceAtLeast(5) }, contentAlignment = Alignment.Center) { Hd("−", 20.sp, C.Cyan) }
                        Hd("$minutes", 22.sp, modifier = Modifier.weight(1f), align = androidx.compose.ui.text.style.TextAlign.Center)
                        Box(Modifier.size(44.dp).clickable { minutes = (minutes + 5).coerceAtMost(300) }, contentAlignment = Alignment.Center) { Hd("+", 20.sp, C.Cyan) }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Label("INTENSITY")
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.height(44.dp)) {
                        Intensity.entries.forEach { i -> Chip(i.label, i == intensity, Modifier.weight(1f).fillMaxHeight()) { intensity = i } }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Field(note, { note = it.take(120) }, "Note (optional)")
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Body("Reward", 11.sp, C.Muted)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Hd("+$xp XP  ", 18.sp, C.Cyan)
                        Hd("+$gold G", 18.sp, C.Gold)
                    }
                    Body("Trains ${type.stat.label} · heals ${minOf(10, minutes / 5)} HP", 11.sp, C.Muted)
                }
                SysButton("LOG IT") {
                    vm.logWorkout(type, minutes, intensity, note)
                    note = ""
                }
            }
        }

        s.penalty?.let { pq ->
            if (!pq.workoutDone) Body("Penalty Quest: a workout of ${Engine.PENALTY_MINUTES}+ minutes today counts toward clearing it.", 12.sp, C.Red)
        }

        s.trial?.let { t ->
            SysWindow(Modifier.fillMaxWidth(), border = C.Gold.copy(alpha = 0.6f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Hd("RANK TRIAL · ${p.rank.letter} → ${t.target.letter}", 15.sp, C.Gold, spacing = 0.1f)
                    Spacer(Modifier.weight(1f))
                    Body("${(t.lengthDays - (today - t.startDay)).coerceAtLeast(0)} days left", 11.sp, C.Muted)
                }
                Spacer(Modifier.height(6.dp))
                TrialBars(t)
            }
        }

        val weekStart = today - 6
        val recent = s.workouts.filter { it.day >= weekStart }.sortedByDescending { it.id }
        Label("LAST 7 DAYS · ${recent.sumOf { it.minutes }} MIN")
        if (recent.isEmpty()) Empty("No sessions this week yet. Log your first one above.")
        recent.forEach { w ->
            Row(Modifier.fillMaxWidth().clickable { deleting = w }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Hd(LocalDate.ofEpochDay(w.day).format(DateTimeFormatter.ofPattern("EEE")).uppercase(), 13.sp, C.Muted, Modifier.width(44.dp))
                Column(Modifier.weight(1f)) {
                    Body("${w.type.label} · ${w.minutes} min · ${w.intensity.label}", 13.sp, weight = FontWeight.Medium)
                    if (w.note.isNotBlank()) Body(w.note, 11.sp, C.Muted)
                }
                Hd("+${w.xp}", 14.sp, C.Cyan)
            }
            HairLine()
        }
    }

    deleting?.let { w ->
        SysDialog("REMOVE SESSION?", { deleting = null }, tone = C.Red) {
            Body("${w.type.label} · ${w.minutes} min. This removes it from your log. XP already earned stays.", 13.sp, C.Soft)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.weight(1f))
                SysButton("CANCEL", color = C.Muted, filled = false) { deleting = null }
                SysButton("REMOVE", color = C.Red) { vm.deleteWorkout(w.id); deleting = null }
            }
        }
    }
}
