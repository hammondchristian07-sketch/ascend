package com.ascend.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.data.GameState
import com.ascend.app.game.Engine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Composable
fun RecordsScreen(s: GameState) {
    val today = Engine.today()
    val byDay = s.history.associateBy { it.day }
    val days = (today - 13..today).toList()
    val xps = days.map { byDay[it]?.xp ?: 0 }
    val maxXp = (xps.maxOrNull() ?: 0).coerceAtLeast(1)
    val activeXps = xps.filter { it > 0 }
    val fmt = DateTimeFormatter.ofPattern("MMM d")

    val thisMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
    val weeks = (3 downTo 0).map { i ->
        val start = thisMonday - i * 7
        start to s.workouts.filter { it.day in start until start + 7 }.sumOf { it.minutes }
    }
    val maxWeek = (weeks.maxOfOrNull { it.second } ?: 0).coerceAtLeast(60)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("RECORDS")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("${s.workouts.size}", "Workouts", C.Cyan, Modifier.weight(1f))
            Tile("${s.history.sumOf { it.tasksDone }}", "Quests cleared", C.Text, Modifier.weight(1f))
            Tile("${s.history.count { it.xp > 0 }}", "Days active", C.Gold, Modifier.weight(1f))
        }

        WeightChart(s)

        SysWindow(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Bottom) {
                Hd("XP, last 14 days", 15.sp, spacing = 0.08f)
                Spacer(Modifier.weight(1f))
                Body(if (activeXps.isEmpty()) "no XP yet" else "avg ${activeXps.average().toInt()} / active day", 11.sp, C.Muted)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().height(120.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                xps.forEachIndexed { i, v ->
                    val color = when {
                        i == xps.lastIndex -> C.Cyan
                        v == 0 -> C.Red.copy(alpha = 0.7f)
                        else -> C.Cyan.copy(alpha = 0.5f)
                    }
                    Box(Modifier.weight(1f).fillMaxHeight((v / maxXp.toFloat()).coerceAtLeast(0.03f)).background(color))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
            Row(Modifier.padding(top = 4.dp)) {
                Body(LocalDate.ofEpochDay(days.first()).format(fmt), 10.sp, C.Muted)
                Spacer(Modifier.weight(1f))
                Body("Today · ${xps.last()} XP", 10.sp, C.Muted)
            }
        }

        SysWindow(Modifier.fillMaxWidth()) {
            Hd("Workout minutes by week", 15.sp, spacing = 0.08f)
            Spacer(Modifier.height(8.dp))
            weeks.forEach { (start, mins) ->
                Row(Modifier.height(28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Body(LocalDate.ofEpochDay(start).format(fmt), 11.sp, C.Muted, Modifier.width(52.dp))
                    Bar(mins / maxWeek.toFloat(), Brush.horizontalGradient(listOf(C.Gold, C.Gold)), 10.dp, Modifier.weight(1f))
                    Hd("$mins", 14.sp, modifier = Modifier.width(38.dp), align = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
        }

        SysWindow(Modifier.fillMaxWidth()) {
            Hd("Best streaks", 15.sp, spacing = 0.08f)
            Spacer(Modifier.height(4.dp))
            val top = s.dailies.sortedByDescending { it.bestStreak }.take(5).filter { it.bestStreak > 0 }
            if (top.isEmpty()) Body("Clear a daily two days in a row to start a streak.", 12.sp, C.Muted)
            top.forEach { d ->
                Row(Modifier.padding(vertical = 5.dp)) {
                    Body(d.name, 13.sp, modifier = Modifier.weight(1f))
                    Hd("${d.bestStreak} days", 15.sp, C.Gold)
                }
            }
        }

        SysWindow(Modifier.fillMaxWidth()) {
            Hd("Daily completion", 15.sp, spacing = 0.08f)
            Spacer(Modifier.height(6.dp))
            val last = s.history.filter { it.dailiesDue > 0 }.takeLast(30)
            if (last.isEmpty()) Body("Shows up after your first full day.", 12.sp, C.Muted)
            else {
                val pct = last.sumOf { it.dailiesDone } * 100 / last.sumOf { it.dailiesDue }
                val perfect = last.count { it.dailiesDone >= it.dailiesDue }
                Body("$pct% of dailies cleared over the last ${last.size} days · $perfect perfect days", 13.sp, C.Soft)
            }
        }
    }
}

@Composable
private fun Tile(value: String, label: String, color: Color, modifier: Modifier) {
    SysWindow(modifier, padding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 12.dp)) {
        Hd(value, 26.sp, color)
        Body(label, 11.sp, C.Muted)
    }
}
