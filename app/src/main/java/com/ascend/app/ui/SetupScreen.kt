package com.ascend.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.data.*
import com.ascend.app.game.Engine
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val BAD_PRESETS = listOf("Soda", "Junk food", "Doomscrolling", "Staying up late", "Vaping or smoking", "Skipping meals", "Too much gaming")
private val STEPS = listOf(
    "Awaken" to "You have been chosen to Ascend.",
    "About you" to "Your starting point. The System tracks your progress from here.",
    "Your goal" to "What do you want your body to do?",
    "Training" to "When will you train, and what matters to you?",
    "Daily life" to "Sleep, water, and the habits you want gone.",
    "Difficulty" to "How hard should the System be on you?",
    "Your first quests" to "Built from your answers.",
)

fun fmtClock(m: Int): String {
    val h = (m / 60) % 24
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "%d:%02d %s".format(h12, m % 60, if (h < 12) "AM" else "PM")
}

private val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

private fun fmtNum(v: Double): String {
    val r = (v * 10).roundToInt() / 10.0
    return if (r % 1.0 == 0.0) r.toInt().toString() else r.toString()
}

/**
 * First-launch setup. Also opened from Settings to redo it, in which case [existing] fills in the
 * current answers and finishing keeps all progress.
 */
@Composable
fun SetupScreen(
    existing: GameState?,
    onCancel: (() -> Unit)?,
    onDone: (name: String, profile: Profile, startKg: Double?, evening: Int?) -> Unit,
) {
    val ctx = LocalContext.current
    val p0 = existing?.profile ?: Profile()
    val lastKg = existing?.weighIns?.lastOrNull()?.kg

    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(existing?.player?.name ?: "") }
    var units by rememberSaveable { mutableStateOf(p0.units) }
    val inches0 = p0.heightCm?.let { (it / Weight.CM_PER_IN).roundToInt() }
    var ft by rememberSaveable { mutableStateOf(inches0?.let { "${it / 12}" } ?: "") }
    var inch by rememberSaveable { mutableStateOf(inches0?.let { "${it % 12}" } ?: "") }
    var cm by rememberSaveable { mutableStateOf(p0.heightCm?.roundToInt()?.toString() ?: "") }
    var weight by rememberSaveable { mutableStateOf(lastKg?.let { fmtNum(Weight.show(p0, it)) } ?: "") }
    var age by rememberSaveable { mutableStateOf(p0.age?.toString() ?: "") }
    var goal by rememberSaveable { mutableStateOf(if (existing == null) WeightGoal.LOSE else p0.goal) }
    var target by rememberSaveable { mutableStateOf(p0.targetWeightKg?.let { fmtNum(Weight.show(p0, it)) } ?: "") }
    var targetDay by rememberSaveable { mutableStateOf(p0.targetDay) }
    var days by rememberSaveable { mutableStateOf(p0.trainingDays.toList()) }
    var minutes by rememberSaveable { mutableIntStateOf(p0.sessionMinutes) }
    var focus by rememberSaveable { mutableStateOf(p0.focus.toList()) }
    var wake by rememberSaveable { mutableIntStateOf(p0.wake) }
    var bed by rememberSaveable { mutableIntStateOf(p0.bed) }
    var water by rememberSaveable { mutableIntStateOf(p0.waterGlasses) }
    var bad by rememberSaveable { mutableStateOf(p0.breakHabits.ifEmpty { if (existing == null) listOf("Soda", "Doomscrolling") else emptyList() }) }
    var custom by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(p0.mode) }
    var weighDay by rememberSaveable { mutableIntStateOf(p0.weighInDay) }
    var evening by rememberSaveable { mutableStateOf(existing?.eveningReminder ?: (21 * 60)) }

    // Switching units converts what was already typed.
    fun switchUnits(u: Units) {
        if (u == units) return
        val toImp = u == Units.IMPERIAL
        fun conv(t: String) = t.replace(',', '.').toDoubleOrNull()?.let { fmtNum(if (toImp) it * Weight.LB_PER_KG else it / Weight.LB_PER_KG) } ?: t
        weight = conv(weight); target = conv(target)
        if (toImp) cm.toDoubleOrNull()?.let { val i = (it / Weight.CM_PER_IN).roundToInt(); ft = "${i / 12}"; inch = "${i % 12}" }
        else { val f = ft.toIntOrNull(); if (f != null) cm = ((f * 12 + (inch.toIntOrNull() ?: 0)) * Weight.CM_PER_IN).roundToInt().toString() }
        units = u
    }

    fun profile(): Profile {
        val tmp = Profile(units = units)
        val heightCm = if (units == Units.IMPERIAL) ft.toIntOrNull()?.let { (it * 12 + (inch.toIntOrNull() ?: 0)) * Weight.CM_PER_IN }
        else cm.toDoubleOrNull()
        val targetKg = if (goal == WeightGoal.NONE || goal == WeightGoal.MAINTAIN) null else Weight.parse(target)?.let { Weight.toKg(tmp, it) }
        val badList = (bad + listOfNotNull(custom.trim().takeIf { it.isNotEmpty() })).distinct()
        return p0.copy(
            units = units, heightCm = heightCm?.takeIf { it in 80.0..260.0 }, age = age.toIntOrNull()?.takeIf { it in 10..110 },
            goal = goal, targetWeightKg = targetKg, targetDay = if (targetKg == null) null else targetDay,
            trainingDays = days.toSet(), sessionMinutes = minutes, focus = focus.map { it }.toSet(),
            wake = wake, bed = bed, waterGlasses = water, breakHabits = badList, mode = mode, weighInDay = weighDay,
        )
    }
    fun startKg(): Double? = Weight.parse(weight)?.let { Weight.toKg(Profile(units = units), it) }

    val unit = if (units == Units.IMPERIAL) "LB" else "KG"

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hd("[ SYSTEM ]", 13.sp, C.Cyan, spacing = 0.3f)
            Spacer(Modifier.weight(1f))
            if (onCancel != null) Box(Modifier.heightIn(min = 40.dp).clickable(onClick = onCancel).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { Hd("CLOSE", 13.sp, C.Muted) }
            Hd("STEP ${step + 1} / ${STEPS.size}", 13.sp, C.Muted)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            STEPS.indices.forEach { i -> Box(Modifier.weight(1f).height(3.dp).background(if (i <= step) C.Cyan else C.Track)) }
        }
        Spacer(Modifier.height(16.dp))
        Hd(STEPS[step].first, 28.sp)
        Spacer(Modifier.height(4.dp))
        Body(STEPS[step].second, 13.sp, C.Soft)
        Spacer(Modifier.height(16.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (step) {
                0 -> {
                    SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
                        Body(
                            "Every workout, every glass of water, every early night makes you stronger here. Miss your dailies and you take damage. Fall to zero and you lose a level.\n\nAnswer a few questions and the System will build your first quests around your goals." +
                                if (existing != null) "\n\nRedoing setup keeps your level, gold and history. New quests are added; nothing is deleted." else "",
                            14.sp, C.Soft,
                        )
                    }
                    Field(name, { name = it.take(24) }, "What should the System call you?")
                }
                1 -> {
                    Column {
                        Label("UNITS"); Spacer(Modifier.height(6.dp))
                        Row {
                            Chip("lb · ft/in", units == Units.IMPERIAL, Modifier.weight(1f)) { switchUnits(Units.IMPERIAL) }
                            Chip("kg · cm", units == Units.METRIC, Modifier.weight(1f)) { switchUnits(Units.METRIC) }
                        }
                    }
                    if (units == Units.IMPERIAL) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Field(ft, { ft = it.filter(Char::isDigit).take(1) }, "Height (ft)", Modifier.weight(1f), number = true)
                        Field(inch, { inch = it.filter(Char::isDigit).take(2) }, "(in)", Modifier.weight(1f), number = true)
                    } else Field(cm, { cm = it.filter(Char::isDigit).take(3) }, "Height (cm)", number = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Field(weight, { weight = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) }, "Current weight (${unit.lowercase()})", Modifier.weight(1f), number = true)
                        Field(age, { age = it.filter(Char::isDigit).take(3) }, "Age (optional)", Modifier.weight(1f), number = true)
                    }
                    Body("Stays on your phone. Only used for your goal and progress chart. Skip anything you'd rather not enter.", 12.sp, C.Muted)
                }
                2 -> {
                    Column {
                        Label("WEIGHT GOAL"); Spacer(Modifier.height(6.dp))
                        WeightGoal.entries.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                                row.forEach { g -> Chip(g.label, goal == g, Modifier.weight(1f).height(48.dp)) { goal = g } }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    if (goal == WeightGoal.LOSE || goal == WeightGoal.GAIN || goal == WeightGoal.MUSCLE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            Field(target, { target = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) },
                                if (goal == WeightGoal.MUSCLE) "Target ($unit, optional)" else "Target ($unit)".lowercase().replaceFirstChar { it.uppercase() }, Modifier.weight(1f), number = true)
                            Column(Modifier.weight(1f)) {
                                Label("BY (OPTIONAL)"); Spacer(Modifier.height(6.dp))
                                Chip(targetDay?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy")) } ?: "Pick a date", targetDay != null, Modifier.fillMaxWidth().height(52.dp)) {
                                    val d = LocalDate.ofEpochDay(targetDay ?: (Engine.today() + 90))
                                    DatePickerDialog(ctx, { _, y, mo, dd -> targetDay = LocalDate.of(y, mo + 1, dd).toEpochDay() }, d.year, d.monthValue - 1, d.dayOfMonth)
                                        .apply { datePicker.minDate = System.currentTimeMillis() }.show()
                                }
                            }
                        }
                        PaceNote(Weight.parse(weight), Weight.parse(target), targetDay, goal, unit.lowercase())
                        if (Weight.parse(weight) == null) Body("Add your current weight on the previous step to track progress toward this.", 12.sp, C.Gold)
                    }
                    if (goal == WeightGoal.MAINTAIN) Body("The System will add a weekly weigh-in so you can keep an eye on it.", 12.sp, C.Muted)
                    if (goal == WeightGoal.NONE) Body("No weigh-ins. You can add a goal later by redoing setup from Settings.", 12.sp, C.Muted)
                }
                3 -> {
                    Column {
                        Label("TRAINING DAYS"); Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, l ->
                                val d = i + 1
                                Chip(l, d in days, Modifier.weight(1f)) { days = if (d in days) days - d else days + d }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Body(if (days.isEmpty()) "No set days. You can still log workouts any time." else "${days.size} day${if (days.size > 1) "s" else ""} a week · hit them all for a weekly bonus", 11.sp, C.Muted)
                    }
                    Column {
                        Label("MINUTES PER SESSION"); Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(20, 30, 45, 60, 90).forEach { m -> Chip("$m", minutes == m, Modifier.weight(1f)) { minutes = m } }
                        }
                    }
                    Column {
                        Label("FOCUS AREAS"); Spacer(Modifier.height(6.dp))
                        Focus.entries.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                                row.forEach { f -> Chip(f.label, f in focus, Modifier.weight(1f)) { focus = if (f in focus) focus - f else focus + f } }
                            }
                        }
                    }
                }
                4 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Label("WAKE UP"); Spacer(Modifier.height(6.dp))
                            Chip(fmtClock(wake), true, Modifier.fillMaxWidth().height(48.dp)) {
                                TimePickerDialog(ctx, { _, h, m -> wake = h * 60 + m }, wake / 60, wake % 60, false).show()
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Label("BEDTIME"); Spacer(Modifier.height(6.dp))
                            Chip(fmtClock(bed), true, Modifier.fillMaxWidth().height(48.dp)) {
                                TimePickerDialog(ctx, { _, h, m -> bed = h * 60 + m }, bed / 60, bed % 60, false).show()
                            }
                        }
                    }
                    Column {
                        Label("WATER GOAL"); Spacer(Modifier.height(6.dp))
                        Row(Modifier.height(48.dp).border(1.dp, C.Line), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(48.dp).clickable { water = (water - 1).coerceAtLeast(0) }, contentAlignment = Alignment.Center) { Hd("−", 20.sp, C.Cyan) }
                            Hd(if (water == 0) "Off" else "$water glasses", 20.sp, modifier = Modifier.weight(1f), align = TextAlign.Center)
                            Box(Modifier.size(48.dp).clickable { water = (water + 1).coerceAtMost(20) }, contentAlignment = Alignment.Center) { Hd("+", 20.sp, C.Cyan) }
                        }
                    }
                    Column {
                        Label("HABITS TO BREAK"); Spacer(Modifier.height(6.dp))
                        (BAD_PRESETS + bad.filter { it !in BAD_PRESETS }).chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                                row.forEach { h -> Chip(h, h in bad, Modifier.weight(1f), color = C.Red) { bad = if (h in bad) bad - h else bad + h } }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Field(custom, { custom = it.take(40) }, "Another habit to break", Modifier.weight(1f))
                            SmallButton("ADD", C.Red) {
                                val c = custom.trim()
                                if (c.isNotEmpty() && c !in bad) bad = bad + c
                                custom = ""
                            }
                        }
                    }
                }
                5 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Label("SYSTEM MODE")
                        Mode.entries.forEach { m ->
                            val sel = m == mode
                            Column(
                                Modifier.fillMaxWidth().border(1.dp, if (sel) C.Cyan else C.Cyan.copy(alpha = 0.35f))
                                    .background(if (sel) C.Cyan.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable { mode = m }.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Hd(m.label, 16.sp, if (sel) C.Cyan else C.Text)
                                Body(m.desc, 12.sp, C.Soft)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (goal != WeightGoal.NONE) Column(Modifier.weight(1f)) {
                            Label("WEIGH-IN DAY"); Spacer(Modifier.height(6.dp))
                            Chip(DAY_NAMES[weighDay - 1], true, Modifier.fillMaxWidth().height(48.dp)) { weighDay = weighDay % 7 + 1 }
                        }
                        Column(Modifier.weight(1f)) {
                            Label("EVENING CHECK-IN"); Spacer(Modifier.height(6.dp))
                            Chip(evening?.let { fmtClock(it) } ?: "Off", evening != null, Modifier.fillMaxWidth().height(48.dp)) {
                                val m = evening ?: (21 * 60)
                                TimePickerDialog(ctx, { _, h, mi -> evening = h * 60 + mi }, m / 60, m % 60, false).show()
                            }
                        }
                    }
                    if (goal != WeightGoal.NONE) Body("Tap the weigh-in day to cycle through the week.", 11.sp, C.Muted)
                }
                else -> {
                    val pf = profile()
                    val (ds, hs, ts) = Engine.planFor(pf)
                    SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            ds.forEach { d ->
                                val tag = if (d.days.size == 1) "WEEKLY" else "DAILY"
                                val sched = when {
                                    d.days.size == 7 -> ""
                                    else -> " · " + d.days.sorted().joinToString(", ") { DAY_NAMES[it - 1].take(3) }
                                }
                                PlanLine(tag, if (tag == "WEEKLY") C.Gold else C.Cyan, d.name + sched + (d.reminder?.let { " · reminder ${fmtClock(it)}" } ?: ""))
                            }
                            hs.filter { it.bad }.forEach { PlanLine("BREAK", C.Red, it.name) }
                            hs.filter { !it.bad }.forEach { PlanLine("HABIT", C.Cyan, it.name) }
                            ts.forEach { PlanLine("TO-DO", C.Soft, it.name) }
                            val sk = startKg()
                            if (pf.targetWeightKg != null && sk != null) PlanLine("GOAL", C.Gold, "${Weight.num(pf, sk)} → ${Weight.fmt(pf, pf.targetWeightKg)} · +200 G when you get there")
                            PlanLine("MODE", C.Muted, pf.mode.label)
                        }
                    }
                    Body(
                        if (existing == null) "Everything can be edited or deleted later. Redo this setup any time from Settings."
                        else "Quests you already have are kept. Only the new ones above are added.",
                        12.sp, C.Muted,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) SysButton("BACK", color = C.Muted, filled = false) { step-- }
            SysButton(if (step == STEPS.lastIndex) "ACCEPT" else "NEXT", Modifier.weight(1f)) {
                if (step < STEPS.lastIndex) step++ else onDone(name.trim(), profile(), startKg(), evening)
            }
        }
    }
}

@Composable
private fun PlanLine(tag: String, color: Color, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Hd(tag, 12.sp, color, Modifier.width(56.dp).padding(top = 2.dp))
        Body(text, 13.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PaceNote(current: Double?, target: Double?, targetDay: Long?, goal: WeightGoal, unit: String) {
    if (current == null || target == null) return
    val diff = target - current
    val wrongWay = (goal == WeightGoal.LOSE && diff >= 0) || ((goal == WeightGoal.GAIN || goal == WeightGoal.MUSCLE) && diff <= 0)
    if (wrongWay) {
        Body("That target is on the other side of your current weight. Double-check it.", 12.sp, C.Gold)
        return
    }
    val weeks = targetDay?.let { ((it - Engine.today()) / 7.0).coerceAtLeast(1.0) }
    val perWeek = weeks?.let { abs(diff) / it }
    val fastLimit = if (unit == "lb") 2.0 else 0.9
    SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Hd("${if (diff < 0) "−" else "+"}${fmtNum(abs(diff))} $unit", 17.sp, C.Gold)
            Body(
                when {
                    perWeek == null -> "No deadline. The System tracks your trend from your weigh-ins."
                    goal == WeightGoal.LOSE && perWeek > fastLimit -> "About ${fmtNum(perWeek)} $unit a week. That's a fast pace; many people find a slower one easier to keep."
                    else -> "Over ${(weeks ?: 0.0).roundToInt()} weeks, about ${fmtNum(perWeek)} $unit a week."
                },
                12.sp, C.Soft, Modifier.weight(1f),
            )
        }
    }
}
