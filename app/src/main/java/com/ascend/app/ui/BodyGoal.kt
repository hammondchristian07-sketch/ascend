package com.ascend.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.data.*
import com.ascend.app.game.Engine
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** Status-screen card: current weight, progress to target, and a LOG WEIGHT button. */
@Composable
fun GoalCard(s: GameState, onLog: () -> Unit) {
    val pf = s.profile
    if (pf.goal == WeightGoal.NONE) return
    val current = s.weighIns.lastOrNull()?.kg
    val start = pf.startWeightKg ?: s.weighIns.firstOrNull()?.kg
    val target = pf.targetWeightKg

    SysWindow(Modifier.fillMaxWidth(), border = C.Gold.copy(alpha = 0.6f), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Hd("BODY GOAL · ${pf.goal.label.uppercase()}", 15.sp, C.Gold, spacing = 0.1f)
            Spacer(Modifier.weight(1f))
            pf.targetDay?.let { Body("by ${LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d"))}", 11.sp, C.Muted) }
        }
        Spacer(Modifier.height(8.dp))
        if (current == null) {
            Body("No weigh-ins yet. Log your weight to start tracking.", 13.sp, C.Soft)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Hd(Weight.num(pf, current), 34.sp)
                Spacer(Modifier.width(6.dp))
                Body(Weight.unit(pf), 13.sp, C.Soft, Modifier.padding(bottom = 4.dp))
                Spacer(Modifier.weight(1f))
                when {
                    pf.goalReachedDay != null -> Hd("GOAL REACHED", 16.sp, C.Gold)
                    target != null -> {
                        Hd(Weight.fmt(pf, abs(target - current)), 18.sp, C.Gold)
                        Body(" to go", 13.sp, C.Soft, Modifier.padding(bottom = 2.dp))
                    }
                    start != null -> {
                        val d = current - start
                        Body("${if (d <= 0) "−" else "+"}${Weight.fmt(pf, abs(d))} since start", 13.sp, C.Soft, Modifier.padding(bottom = 2.dp))
                    }
                }
            }
            if (target != null && start != null && abs(target - start) > 0.01) {
                val frac = ((start - current) / (start - target)).toFloat()
                Spacer(Modifier.height(8.dp))
                Bar(frac, Brush.horizontalGradient(listOf(C.Gold, C.Gold)))
                Row(Modifier.padding(top = 4.dp)) {
                    Body("Start ${Weight.num(pf, start)}", 11.sp, C.Muted)
                    Spacer(Modifier.weight(1f))
                    Body("Target ${Weight.num(pf, target)}", 11.sp, C.Muted)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Body("Weigh-in day: ${DAY_NAMES[pf.weighInDay - 1]}", 12.sp, C.Soft, Modifier.weight(1f))
            SmallButton("LOG WEIGHT", C.Gold, onClick = onLog)
        }
    }
}

@Composable
fun WeighInDialog(s: GameState, onSave: (Double) -> Unit, onDismiss: () -> Unit) {
    val pf = s.profile
    var text by remember { mutableStateOf(s.weighIns.lastOrNull()?.let { Weight.num(pf, it.kg) } ?: "") }
    val parsed = Weight.parse(text)
    SysDialog("WEIGH-IN", onDismiss, tone = C.Gold) {
        Field(text, { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) }, "Today's weight (${Weight.unit(pf)})", number = true)
        Spacer(Modifier.height(8.dp))
        Body(
            if (pf.targetWeightKg != null && pf.goalReachedDay == null) "Clears your weigh-in quest if it's due. Reach your target for +200 G."
            else "Clears your weigh-in quest if it's due.",
            12.sp, C.Muted,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.weight(1f))
            SysButton("CANCEL", color = C.Muted, filled = false, onClick = onDismiss)
            SysButton("SAVE", color = C.Gold, enabled = parsed != null) { parsed?.let { onSave(Weight.toKg(pf, it)) } }
        }
    }
}

/** Records chart: weigh-ins over time with a dashed target line. */
@Composable
fun WeightChart(s: GameState) {
    val pf = s.profile
    if (pf.goal == WeightGoal.NONE && s.weighIns.isEmpty()) return
    val pts = s.weighIns.takeLast(26)
    SysWindow(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Hd("Weight", 15.sp, spacing = 0.08f)
            Spacer(Modifier.weight(1f))
            if (pts.size >= 2) {
                val d = pts.last().kg - pts.first().kg
                val weeks = ((pts.last().day - pts.first().day) / 7.0).let { if (it < 1) "${pts.last().day - pts.first().day} days" else "${it.toInt()} weeks" }
                Body("${if (d <= 0) "−" else "+"}${Weight.fmt(pf, abs(d))} in $weeks", 11.sp, C.Muted)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (pts.size < 2) {
            Body(if (pts.isEmpty()) "Log your weight to start the chart." else "One more weigh-in and your trend shows up here.", 12.sp, C.Muted)
            return@SysWindow
        }
        val target = pf.targetWeightKg
        val values = pts.map { it.kg } + listOfNotNull(target)
        val lo = values.min() - 0.5
        val hi = values.max() + 0.5
        val d0 = pts.first().day
        val span = (pts.last().day - d0).coerceAtLeast(1)
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            fun x(day: Long) = 8f + (size.width - 16f) * ((day - d0).toFloat() / span)
            fun y(kg: Double) = 8f + (size.height - 16f) * (1f - ((kg - lo) / (hi - lo)).toFloat())
            if (target != null) {
                drawLine(C.Gold.copy(alpha = 0.6f), Offset(0f, y(target)), Offset(size.width, y(target)), 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
            }
            val path = Path()
            pts.forEachIndexed { i, w -> if (i == 0) path.moveTo(x(w.day), y(w.kg)) else path.lineTo(x(w.day), y(w.kg)) }
            drawPath(path, C.Cyan, style = Stroke(width = 5f))
            pts.forEach { w -> drawCircle(C.Cyan, 5f, Offset(x(w.day), y(w.kg))) }
            drawCircle(C.Cyan, 9f, Offset(x(pts.last().day), y(pts.last().kg)))
        }
        val fmt = DateTimeFormatter.ofPattern("MMM d")
        Row(Modifier.padding(top = 4.dp)) {
            Body(LocalDate.ofEpochDay(d0).format(fmt), 10.sp, C.Muted)
            Spacer(Modifier.weight(1f))
            if (target != null) Body("target ${Weight.num(pf, target)}", 10.sp, C.Gold)
            Spacer(Modifier.weight(1f))
            Body(LocalDate.ofEpochDay(pts.last().day).format(fmt), 10.sp, C.Muted)
        }
        Spacer(Modifier.height(4.dp))
        val today = Engine.today()
        if (pts.last().day != today) Body("Last weigh-in ${LocalDate.ofEpochDay(pts.last().day).format(fmt)}", 11.sp, C.Muted)
    }
}
