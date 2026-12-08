package com.ascend.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.GameViewModel
import com.ascend.app.data.GameState
import com.ascend.app.data.Stat
import com.ascend.app.game.Engine
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Hex = GenericShape { size, _ ->
    moveTo(size.width / 2f, 0f)
    lineTo(size.width, size.height * 0.18f)
    lineTo(size.width, size.height * 0.82f)
    lineTo(size.width / 2f, size.height)
    lineTo(0f, size.height * 0.82f)
    lineTo(0f, size.height * 0.18f)
    close()
}

@Composable
fun StatusScreen(s: GameState, vm: GameViewModel, openSettings: () -> Unit) {
    val p = s.player
    val today = Engine.today()
    val maxHp = Engine.maxHp(p)
    val need = Engine.xpToNext(p.level)
    val locked = Engine.isLevelLocked(p)
    var weighing by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("STATUS")
            Spacer(Modifier.weight(1f))
            Body(LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d")), 12.sp, C.Muted)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(44.dp).clickable(onClick = openSettings), contentAlignment = Alignment.Center) { Hd("⚙", 20.sp, C.Muted) }
        }

        SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    Modifier.size(74.dp, 84.dp).clip(Hex).background(C.Cyan.copy(alpha = 0.08f)).border(1.dp, C.Cyan, Hex),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Body("RANK", 10.sp, C.Muted, weight = FontWeight.SemiBold)
                        Hd(p.rank.letter, 40.sp, C.Cyan)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Hd(p.name, 24.sp)
                    Body("Title: ${p.rank.title}", 12.sp, C.Gold)
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 6.dp)) {
                        Body("LV ", 12.sp, C.Muted)
                        Hd("${p.level}", 38.sp)
                        Spacer(Modifier.weight(1f))
                        Body("Gold ", 12.sp, C.Muted)
                        Hd("${p.gold}", 18.sp, C.Gold)
                    }
                }
            }
        }

        SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Row { Body("HP", 12.sp, C.Red, weight = FontWeight.SemiBold); Spacer(Modifier.weight(1f)); Body("${p.hp} / $maxHp", 12.sp, C.Soft) }
            Spacer(Modifier.height(5.dp))
            Bar(p.hp / maxHp.toFloat(), C.HpBar)
            Spacer(Modifier.height(10.dp))
            Row {
                Body("XP", 12.sp, C.Cyan, weight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Body(if (locked && p.xp >= need) "LEVEL SEALED · clear your Rank Trial" else "${p.xp} / $need", 12.sp, if (locked && p.xp >= need) C.Gold else C.Soft)
            }
            Spacer(Modifier.height(5.dp))
            Bar(p.xp / need.toFloat(), C.XpBar)
            if (p.shields > 0) {
                Spacer(Modifier.height(8.dp))
                Body("Streak Shields ready: ${p.shields}", 12.sp, C.Cyan)
            }
        }

        GoalCard(s) { weighing = true }

        s.penalty?.let { pq ->
            val leftDailies = Engine.dueToday(s, today).count { it.doneDay != today }
            Row(
                Modifier.fillMaxWidth().border(1.dp, C.Red.copy(alpha = 0.6f)).background(Color(0x59781424)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Hd("!", 24.sp, C.Red)
                Column(Modifier.weight(1f)) {
                    Body("Penalty Quest active", 13.sp, Color(0xFFFF8D99), weight = FontWeight.Bold)
                    Body(
                        "Workout ${Engine.PENALTY_MINUTES}+ min: ${if (pq.workoutDone) "done" else "not yet"} · Dailies left: $leftDailies. Finish before midnight or take ${s.profile.mode.penaltyDamage} damage.",
                        12.sp, C.Text,
                    )
                }
            }
        }

        s.trial?.let { t ->
            SysWindow(Modifier.fillMaxWidth(), border = C.Gold.copy(alpha = 0.6f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Hd("RANK TRIAL · ${p.rank.letter} → ${t.target.letter}", 15.sp, C.Gold, spacing = 0.1f)
                    Spacer(Modifier.weight(1f))
                    Body("${(t.lengthDays - (today - t.startDay)).coerceAtLeast(0)} days left", 11.sp, C.Muted)
                }
                Spacer(Modifier.height(8.dp))
                TrialBars(t)
            }
        }

        SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Hd("STATS", 15.sp, C.Cyan, spacing = 0.12f)
                Spacer(Modifier.weight(1f))
                Body("Available points: ${p.points}", 12.sp, if (p.points > 0) C.Gold else C.Muted)
            }
            Spacer(Modifier.height(6.dp))
            Stat.entries.forEach { st ->
                HairLine()
                Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Hd(st.label, 15.sp, modifier = Modifier.width(46.dp))
                    Column(Modifier.weight(1f)) {
                        Body(st.hint, 12.sp, C.Muted)
                        val prog = (s.statProgress[st] ?: 0) / Engine.STAT_TRAINING_STEP.toFloat()
                        Bar(prog, Brush.horizontalGradient(listOf(C.CyanDeep, C.CyanDeep)), 2.dp, Modifier.padding(top = 4.dp, end = 12.dp))
                    }
                    Hd("${Engine.stat(p, st)}", 20.sp, modifier = Modifier.width(34.dp), align = androidx.compose.ui.text.style.TextAlign.End)
                    Spacer(Modifier.width(8.dp))
                    SquareButton("+", C.Cyan, 36.dp, enabled = p.points > 0) { vm.spendPoint(st) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Body("Stats also grow on their own as you clear quests tagged with them.", 11.sp, C.Muted)
        }
    }

    if (weighing) WeighInDialog(s, onSave = { vm.logWeight(it); weighing = false }) { weighing = false }
}

@Composable
fun TrialBars(t: com.ascend.app.data.RankTrial) {
    Body("Log ${t.workoutsNeeded} workouts and clear every daily on ${t.perfectNeeded} days.", 12.sp, C.Soft)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Body("Workouts ${t.workouts}/${t.workoutsNeeded}", 11.sp, C.Muted)
            Bar(t.workouts / t.workoutsNeeded.toFloat(), Brush.horizontalGradient(listOf(C.Gold, C.Gold)), 6.dp, Modifier.padding(top = 4.dp))
        }
        Column(Modifier.weight(1f)) {
            Body("Perfect days ${t.perfectDays}/${t.perfectNeeded}", 11.sp, C.Muted)
            Bar(t.perfectDays / t.perfectNeeded.toFloat(), Brush.horizontalGradient(listOf(C.Gold, C.Gold)), 6.dp, Modifier.padding(top = 4.dp))
        }
    }
}
