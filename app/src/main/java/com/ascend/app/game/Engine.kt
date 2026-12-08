package com.ascend.app.game

import com.ascend.app.data.*
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Tone { INFO, GOLD, DANGER }

/** A "System" message shown to the player as a pop-up (big) or a toast (small). */
data class SysEvent(
    val tone: Tone,
    val tag: String,
    val title: String,
    val body: String = "",
    val big: Boolean = false,
)

data class Result(val state: GameState, val events: List<SysEvent> = emptyList())

object Engine {
    const val PENALTY_DAMAGE = 15
    const val PENALTY_MINUTES = 20
    const val POINTS_PER_LEVEL = 3
    const val STAT_TRAINING_STEP = 250

    fun today(): Long = LocalDate.now().toEpochDay()
    fun dayOfWeek(day: Long): Int = LocalDate.ofEpochDay(day).dayOfWeek.value

    fun stat(p: Player, s: Stat) = p.stats[s] ?: 1
    fun maxHp(p: Player) = 50 + stat(p, Stat.VIT) * 5
    fun xpToNext(level: Int) = (60 * level.toDouble().pow(1.3)).roundToInt() + 40

    /** Highest level reachable before the next Rank Trial must be cleared. */
    fun levelCap(p: Player) = p.rank.next()?.minLevel ?: Int.MAX_VALUE
    fun isLevelLocked(p: Player) = p.level >= levelCap(p)

    fun critChance(p: Player) = min(0.4, stat(p, Stat.SEN) * 0.015)
    fun damageFor(s: GameState, d: Difficulty) =
        max(1, ((d.damage - stat(s.player, Stat.VIT) / 4) * s.profile.mode.damageMult).roundToInt())

    fun isDue(d: Daily, day: Long) = dayOfWeek(day) in d.days
    fun dueToday(s: GameState, day: Long = today()) = s.dailies.filter { isDue(it, day) }

    fun workoutXp(p: Player, type: WorkoutType, minutes: Int, intensity: Intensity): Int =
        (minutes * intensity.mult * (1 + stat(p, Stat.STR) * 0.02)).roundToInt().coerceAtLeast(1)

    fun goldFor(p: Player, xp: Int): Int = (xp / 4.0 * (1 + stat(p, Stat.AGI) * 0.03)).roundToInt()

    private fun nextId(s: GameState): Pair<Long, GameState> = s.nextId to s.copy(nextId = s.nextId + 1)

    // ---------- history ----------

    private fun record(s: GameState, day: Long, f: (DayRecord) -> DayRecord): GameState {
        val existing = s.history.find { it.day == day } ?: DayRecord(day)
        val updated = f(existing)
        val list = (s.history.filter { it.day != day } + updated).sortedBy { it.day }.takeLast(180)
        return s.copy(history = list)
    }

    // ---------- core reward / damage ----------

    /** Gives XP and gold, rolls a critical, trains the stat, and handles level-ups. */
    fun award(s0: GameState, baseXp: Int, stat: Stat, xpBonusStat: Stat, day: Long = today()): Triple<GameState, Int, Int> {
        val p = s0.player
        var xp = (baseXp * (1 + stat(p, xpBonusStat) * 0.02)).roundToInt()
        val crit = Random.nextDouble() < critChance(p)
        if (crit) xp = (xp * 1.5).roundToInt()
        val gold = goldFor(p, xp)
        var s = s0.copy(player = p.copy(xp = p.xp + xp, gold = p.gold + gold))
        s = record(s, day) { it.copy(xp = it.xp + xp) }
        if (crit) pendingEvents += SysEvent(Tone.GOLD, "CRITICAL", "Critical! x1.5 XP")
        s = trainStat(s, stat, xp)
        s = applyLevelUps(s)
        return Triple(s, xp, gold)
    }

    /** Events produced by the last [award] call (read right after calling it). */
    val pendingEvents = mutableListOf<SysEvent>()

    private fun trainStat(s: GameState, stat: Stat, xp: Int): GameState {
        val p = s.player
        val prog = (s.statProgress[stat] ?: 0) + xp
        val gained = prog / STAT_TRAINING_STEP
        val newProg = s.statProgress + (stat to prog % STAT_TRAINING_STEP)
        if (gained <= 0) return s.copy(statProgress = newProg)
        pendingEvents += SysEvent(Tone.INFO, "TRAINING", "${stat.label} +$gained", "Your training paid off.")
        val stats = p.stats + (stat to stat(p, stat) + gained)
        return s.copy(statProgress = newProg, player = p.copy(stats = stats))
    }

    private fun applyLevelUps(s0: GameState): GameState {
        var s = s0
        var p = s.player
        val start = p.level
        while (p.xp >= xpToNext(p.level) && p.level < levelCap(p)) {
            p = p.copy(xp = p.xp - xpToNext(p.level), level = p.level + 1, points = p.points + POINTS_PER_LEVEL)
        }
        if (p.level > start) {
            p = p.copy(hp = maxHp(p))
            val gained = p.level - start
            pendingEvents += SysEvent(
                Tone.INFO, "SYSTEM", "LEVEL UP", "LV $start → LV ${p.level}\nHP fully restored · +${gained * POINTS_PER_LEVEL} stat points", big = true,
            )
        }
        s = s.copy(player = p)
        return checkTrialUnlock(s)
    }

    private fun checkTrialUnlock(s: GameState): GameState {
        val p = s.player
        val next = p.rank.next() ?: return s
        if (s.trial == null && p.level >= next.minLevel) {
            pendingEvents += SysEvent(
                Tone.GOLD, "RANK TRIAL UNLOCKED", "${p.rank.letter} → ${next.letter}",
                "Your level is sealed until you clear the trial.\nLog ${RankTrial(next, 0).workoutsNeeded} workouts and clear every daily on ${RankTrial(next, 0).perfectNeeded} days within 7 days.",
                big = true,
            )
            return s.copy(trial = RankTrial(next, today()))
        }
        return s
    }

    fun damage(s: GameState, amount: Int): GameState {
        val p = s.player
        val hp = p.hp - amount
        if (hp > 0) return s.copy(player = p.copy(hp = hp))
        val newLevel = max(1, p.level - 1)
        pendingEvents += SysEvent(
            Tone.DANGER, "WARNING", "YOU HAVE FALLEN",
            "HP hit zero. Lost a level and half your gold.\nGet back up.", big = true,
        )
        val np = p.copy(level = newLevel, xp = 0, gold = p.gold / 2)
        return s.copy(player = np.copy(hp = maxHp(np)))
    }

    private fun drain(): List<SysEvent> = pendingEvents.toList().also { pendingEvents.clear() }

    // ---------- daily rollover ----------

    fun rollover(s0: GameState, today: Long = today()): Result {
        pendingEvents.clear()
        if (s0.lastProcessedDay < 0) return Result(s0.copy(lastProcessedDay = today))
        if (today <= s0.lastProcessedDay) return Result(s0)
        var s = s0
        val y = today - 1

        // Damage only for yesterday, like Habitica: long absences don't stack punishments.
        val due = dueToday(s, y)
        val missed = due.filter { it.doneDay != y }
        var shields = s.player.shields
        var unshielded = 0
        var hurt = 0
        for (d in missed) {
            if (shields > 0) shields-- else {
                unshielded++
                hurt += damageFor(s, d.difficulty)
            }
        }
        s = s.copy(
            player = s.player.copy(shields = shields),
            dailies = s.dailies.map { d -> if (isDue(d, y) && d.doneDay != y) d.copy(streak = 0) else d },
        )
        s = record(s, y) { it.copy(dailiesDue = due.size, dailiesDone = due.size - missed.size) }
        if (missed.isNotEmpty()) {
            val used = s0.player.shields - shields
            val body = buildString {
                append("${missed.size} daily${if (missed.size > 1) "s" else ""} left undone. −$hurt HP.")
                if (used > 0) append("\nStreak Shield blocked $used.")
            }
            pendingEvents += SysEvent(Tone.DANGER, "WARNING", "Missed dailies", body)
        }
        if (hurt > 0) s = damage(s, hurt)

        // Unfinished penalty quest
        val mode = s.profile.mode
        val pq = s.penalty
        if (pq != null && pq.issuedDay < today) {
            pendingEvents += SysEvent(Tone.DANGER, "WARNING", "Penalty Quest failed", "−${mode.penaltyDamage} HP.")
            s = damage(s.copy(penalty = null), mode.penaltyDamage)
        }
        if (unshielded >= mode.penaltyAt) {
            s = s.copy(penalty = PenaltyQuest(today, unshielded))
            pendingEvents += SysEvent(
                Tone.DANGER, "WARNING", "PENALTY QUEST",
                "$unshielded ${if (unshielded == 1) "daily" else "dailies"} left undone yesterday. −$hurt HP.\nClear a $PENALTY_MINUTES-minute workout and every daily before midnight, or take ${mode.penaltyDamage} more damage.",
                big = true,
            )
        }

        // Rank trial: perfect day + expiry
        s.trial?.let { t ->
            var nt = t
            if (due.isNotEmpty() && missed.isEmpty() && y >= t.startDay) nt = nt.copy(perfectDays = nt.perfectDays + 1)
            if (today - nt.startDay >= nt.lengthDays && !trialDone(nt)) {
                pendingEvents += SysEvent(Tone.DANGER, "RANK TRIAL", "Trial failed", "The trial restarts today. You can do this.")
                nt = RankTrial(nt.target, today)
            }
            s = s.copy(trial = nt)
        }
        s = checkTrialComplete(s)
        return Result(s.copy(lastProcessedDay = today), drain())
    }

    private fun trialDone(t: RankTrial) = t.workouts >= t.workoutsNeeded && t.perfectDays >= t.perfectNeeded

    private fun checkTrialComplete(s0: GameState): GameState {
        val t = s0.trial ?: return s0
        if (!trialDone(t)) return s0
        val p = s0.player
        val from = p.rank
        var s = s0.copy(trial = null, player = p.copy(rank = t.target, gold = p.gold + 100 * t.target.ordinal))
        pendingEvents += SysEvent(
            Tone.GOLD, "RANK TRIAL CLEARED", "${from.letter} → ${t.target.letter}",
            "New title: ${t.target.title}\n+${100 * t.target.ordinal} gold · level cap raised to ${levelCap(s.player)}", big = true,
        )
        s = applyLevelUps(s)
        return s
    }

    private fun checkPenaltyCleared(s: GameState, day: Long): GameState {
        val pq = s.penalty ?: return s
        if (pq.issuedDay != day || !pq.workoutDone) return s
        if (dueToday(s, day).any { it.doneDay != day }) return s
        pendingEvents += SysEvent(Tone.INFO, "SYSTEM", "Penalty Quest cleared", "You survived. Keep going.")
        return s.copy(penalty = null)
    }

    // ---------- actions ----------

    fun toggleDaily(s0: GameState, id: Long, day: Long = today()): Result {
        pendingEvents.clear()
        val d = s0.dailies.find { it.id == id } ?: return Result(s0)
        if (d.doneDay == day) {
            // Undo: take back what was given.
            val p = s0.player
            val s = s0.copy(
                player = p.copy(xp = max(0, p.xp - d.lastAwardXp), gold = max(0, p.gold - d.lastAwardGold)),
                dailies = s0.dailies.map { if (it.id == id) it.copy(doneDay = -1, streak = max(0, it.streak - 1)) else it },
            )
            return Result(record(s, day) { it.copy(xp = max(0, it.xp - d.lastAwardXp), tasksDone = max(0, it.tasksDone - 1)) })
        }
        // streak bonus: +2% per streak day, up to +40%
        val base = (d.difficulty.xp * (1 + min(0.4, d.streak * 0.02))).roundToInt()
        val (s1, xp, gold) = award(s0, base, d.stat, Stat.INT, day)
        val events = drain().toMutableList()
        var s = s1.copy(
            dailies = s1.dailies.map {
                if (it.id == id) {
                    val st = it.streak + 1
                    it.copy(doneDay = day, streak = st, bestStreak = max(it.bestStreak, st), lastAwardXp = xp, lastAwardGold = gold)
                } else it
            },
        )
        s = record(s, day) { it.copy(tasksDone = it.tasksDone + 1) }
        events.add(0, SysEvent(Tone.INFO, "QUEST CLEARED", "+$xp XP  +$gold G", d.name))
        s = checkPenaltyCleared(s, day)
        return Result(s, events + drain())
    }

    fun habitPlus(s0: GameState, id: Long): Result {
        pendingEvents.clear()
        val h = s0.habits.find { it.id == id } ?: return Result(s0)
        val (s1, xp, gold) = award(s0, max(3, h.difficulty.xp / 2), h.stat, Stat.INT)
        val events = drain()
        val s = s1.copy(habits = s1.habits.map { if (it.id == id) it.copy(plus = it.plus + 1) else it })
        return Result(s, listOf(SysEvent(Tone.INFO, "GOOD HABIT", "+$xp XP  +$gold G", h.name)) + events)
    }

    fun habitMinus(s0: GameState, id: Long): Result {
        pendingEvents.clear()
        val h = s0.habits.find { it.id == id } ?: return Result(s0)
        val dmg = damageFor(s0, h.difficulty)
        var s = s0.copy(habits = s0.habits.map { if (it.id == id) it.copy(minus = it.minus + 1) else it })
        s = damage(s, dmg)
        return Result(s, listOf(SysEvent(Tone.DANGER, "SLIP", "−$dmg HP", h.name)) + drain())
    }

    fun completeTodo(s0: GameState, id: Long): Result {
        pendingEvents.clear()
        val t = s0.todos.find { it.id == id && !it.done } ?: return Result(s0)
        val day = today()
        val (s1, xp, gold) = award(s0, t.difficulty.xp, t.stat, Stat.INT, day)
        val events = drain()
        var s = s1.copy(todos = s1.todos.map { if (it.id == id) it.copy(done = true, doneDay = day) else it })
        s = record(s, day) { it.copy(tasksDone = it.tasksDone + 1) }
        return Result(s, listOf(SysEvent(Tone.INFO, "QUEST CLEARED", "+$xp XP  +$gold G", t.name)) + events)
    }

    fun logWorkout(s0: GameState, type: WorkoutType, minutes: Int, intensity: Intensity, note: String): Result {
        pendingEvents.clear()
        val day = today()
        val base = workoutXp(s0.player.copy(stats = s0.player.stats + (Stat.STR to 0)), type, minutes, intensity)
        val (s1, xp, gold) = award(s0, base, type.stat, Stat.STR, day)
        val events = drain().toMutableList()
        val (id, s2) = nextId(s1)
        var s = s2.copy(workouts = (s2.workouts + Workout(id, day, type, minutes, intensity, note.trim(), xp)).takeLast(1000))
        val heal = min(10, minutes / 5)
        if (heal > 0) s = s.copy(player = s.player.copy(hp = min(maxHp(s.player), s.player.hp + heal)))
        s = record(s, day) { it.copy(workouts = it.workouts + 1, workoutMinutes = it.workoutMinutes + minutes) }
        s.trial?.let { s = s.copy(trial = it.copy(workouts = it.workouts + 1)) }
        s.penalty?.let { if (it.issuedDay == day && minutes >= PENALTY_MINUTES) s = s.copy(penalty = it.copy(workoutDone = true)) }
        events.add(0, SysEvent(Tone.INFO, "TRAINING LOGGED", "+$xp XP  +$gold G", "${type.label} · $minutes min${if (heal > 0) " · +$heal HP" else ""}"))
        // Auto-clear the scheduled "Train" daily once today's minutes reach the session goal.
        val todayMinutes = s.workouts.filter { it.day == day }.sumOf { it.minutes }
        s.dailies.firstOrNull { it.kind == "train" && isDue(it, day) && it.doneDay != day }?.let { d ->
            if (todayMinutes >= s.profile.sessionMinutes) {
                val r = toggleDaily(s, d.id, day)
                s = r.state
                events += r.events
            }
        }
        // Weekly training goal bonus
        val monday = LocalDate.ofEpochDay(day).with(java.time.DayOfWeek.MONDAY).toEpochDay()
        val goalCount = s.profile.trainingDays.size
        val weekCount = s.workouts.filter { it.day >= monday }.map { it.day }.distinct().size
        if (goalCount > 0 && weekCount >= goalCount && s.weeklyBonusWeek != monday) {
            val (s3, bxp, bgold) = award(s, 50, Stat.VIT, Stat.STR, day)
            s = s3.copy(weeklyBonusWeek = monday)
            events += SysEvent(Tone.GOLD, "WEEKLY GOAL", "+$bxp XP  +$bgold G", "$goalCount training days this week. Well done.")
        }
        s = checkPenaltyCleared(s, day)
        s = checkTrialComplete(s)
        return Result(s, events + drain())
    }

    fun deleteWorkout(s: GameState, id: Long): GameState = s.copy(workouts = s.workouts.filter { it.id != id })

    fun spendPoint(s: GameState, stat: Stat): GameState {
        val p = s.player
        if (p.points <= 0) return s
        return s.copy(player = p.copy(points = p.points - 1, stats = p.stats + (stat to stat(p, stat) + 1)))
    }

    enum class Item(val label: String, val desc: String, val price: Int) {
        POTION("Recovery Potion", "Restore 15 HP", 25),
        SHIELD("Streak Shield", "Blocks damage from 1 missed daily", 40),
        RESTORE("Full Restore", "Refill HP to max", 60),
    }

    fun buyItem(s: GameState, item: Item): Result {
        val p = s.player
        if (p.gold < item.price) return Result(s, listOf(SysEvent(Tone.DANGER, "SHOP", "Not enough gold")))
        val np = when (item) {
            Item.POTION -> p.copy(hp = min(maxHp(p), p.hp + 15))
            Item.SHIELD -> p.copy(shields = p.shields + 1)
            Item.RESTORE -> p.copy(hp = maxHp(p))
        }.copy(gold = p.gold - item.price)
        return Result(s.copy(player = np), listOf(SysEvent(Tone.GOLD, "PURCHASED", item.label, "−${item.price} G")))
    }

    fun buyReward(s: GameState, id: Long): Result {
        val r = s.rewards.find { it.id == id } ?: return Result(s)
        val p = s.player
        if (p.gold < r.price) return Result(s, listOf(SysEvent(Tone.DANGER, "SHOP", "Not enough gold")))
        return Result(
            s.copy(player = p.copy(gold = p.gold - r.price)),
            listOf(SysEvent(Tone.GOLD, "REWARD CLAIMED", r.name, "−${r.price} G · enjoy it")),
        )
    }

    // ---------- editing ----------

    fun addDaily(s: GameState, d: Daily): GameState { val (id, n) = nextId(s); return n.copy(dailies = n.dailies + d.copy(id = id)) }
    fun addHabit(s: GameState, h: Habit): GameState { val (id, n) = nextId(s); return n.copy(habits = n.habits + h.copy(id = id)) }
    fun addTodo(s: GameState, t: Todo): GameState { val (id, n) = nextId(s); return n.copy(todos = n.todos + t.copy(id = id)) }
    fun addReward(s: GameState, r: Reward): GameState { val (id, n) = nextId(s); return n.copy(rewards = n.rewards + r.copy(id = id)) }

    // ---------- weight ----------

    fun logWeight(s0: GameState, kg: Double, day: Long = today()): Result {
        pendingEvents.clear()
        val events = mutableListOf<SysEvent>()
        var s = s0.copy(weighIns = (s0.weighIns.filter { it.day != day } + WeighIn(day, kg)).sortedBy { it.day }.takeLast(400))
        val pf = s.profile
        events += SysEvent(Tone.GOLD, "WEIGH-IN", Weight.fmt(pf, kg), "Logged for today")
        s.dailies.firstOrNull { it.kind == "weigh_in" && isDue(it, day) && it.doneDay != day }?.let { d ->
            val r = toggleDaily(s, d.id, day)
            s = r.state
            events += r.events
        }
        val t = pf.targetWeightKg
        val reached = t != null && pf.goalReachedDay == null && when (pf.goal) {
            WeightGoal.LOSE -> kg <= t
            WeightGoal.GAIN, WeightGoal.MUSCLE -> kg >= t
            else -> false
        }
        if (reached) {
            s = s.copy(profile = pf.copy(goalReachedDay = day), player = s.player.copy(gold = s.player.gold + 200))
            pendingEvents += SysEvent(
                Tone.GOLD, "GOAL REACHED", Weight.fmt(pf, kg),
                "You hit your target weight.\n+200 G. Set a new goal from Settings when you're ready.", big = true,
            )
        }
        return Result(s, events + drain())
    }

    // ---------- first-launch setup ----------

    private fun fmt12(m: Int): String {
        val h = (m / 60) % 24
        val mm = m % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return if (mm == 0) "$h12 ${if (h < 12) "AM" else "PM"}" else "$h12:%02d ${if (h < 12) "AM" else "PM"}".format(mm)
    }

    private fun wrap(m: Int) = ((m % 1440) + 1440) % 1440

    /** The quests the System builds from the setup answers. */
    fun planFor(pf: Profile): Triple<List<Daily>, List<Habit>, List<Todo>> {
        val d = mutableListOf<Daily>()
        if (pf.trainingDays.isNotEmpty()) d += Daily(0, "Train ${pf.sessionMinutes} min", Difficulty.HARD, Stat.STR, pf.trainingDays, reminder = 18 * 60, kind = "train")
        if (pf.waterGlasses > 0) d += Daily(0, "Drink ${pf.waterGlasses} glasses of water", Difficulty.EASY, Stat.VIT, reminder = wrap(pf.wake + 60))
        if (Focus.SLEEP in pf.focus) d += Daily(0, "In bed by ${fmt12(pf.bed)}", Difficulty.NORMAL, Stat.VIT, reminder = wrap(pf.bed - 30))
        if (Focus.STRENGTH in pf.focus) d += Daily(0, "50 push-ups", Difficulty.NORMAL, Stat.STR)
        if (Focus.CARDIO in pf.focus) d += Daily(0, "20-minute walk or run", Difficulty.NORMAL, Stat.AGI)
        if (Focus.FLEXIBILITY in pf.focus) d += Daily(0, "Stretch 10 minutes", Difficulty.EASY, Stat.AGI)
        if (Focus.NUTRITION in pf.focus) d += Daily(0, "Eat vegetables with two meals", Difficulty.NORMAL, Stat.VIT)
        if (Focus.MIND in pf.focus) d += Daily(0, "5 minutes of meditation or journaling", Difficulty.EASY, Stat.SEN)
        if (Focus.LEARNING in pf.focus) d += Daily(0, "Read 20 pages", Difficulty.NORMAL, Stat.INT, reminder = wrap(pf.bed - 60))
        if (pf.goal != WeightGoal.NONE) d += Daily(0, "Weigh-in", Difficulty.EASY, Stat.VIT, setOf(pf.weighInDay), reminder = wrap(pf.wake + 15), kind = "weigh_in")

        val h = mutableListOf<Habit>()
        pf.breakHabits.forEach { h += Habit(0, it, good = false, bad = true, difficulty = Difficulty.NORMAL, stat = Stat.SEN) }
        if (Focus.HYDRATION in pf.focus) h += Habit(0, "Choose water over another drink", good = true, bad = false, stat = Stat.VIT)
        if (Focus.CARDIO in pf.focus) h += Habit(0, "Take the stairs", good = true, bad = false, stat = Stat.AGI)

        val t = mutableListOf<Todo>()
        t += Todo(0, "Plan this week's workouts", Difficulty.EASY, Stat.INT)
        if (pf.goal != WeightGoal.NONE) t += Todo(0, "Take a starting photo to compare later", Difficulty.EASY, Stat.SEN)
        t += Todo(0, "Add a reward you really want in the Shop", Difficulty.EASY, Stat.INT)
        return Triple(d, h, t)
    }

    /**
     * Applies the setup answers. On first launch it builds a new game; when redone from Settings it keeps
     * all progress and only adds quests that don't exist yet.
     */
    fun applySetup(existing: GameState?, name: String, pf: Profile, startKg: Double?): GameState {
        val today = today()
        var s = existing ?: GameState(lastProcessedDay = today)
        val profile = pf.copy(startWeightKg = startKg ?: existing?.profile?.startWeightKg, goalReachedDay = null)
        s = s.copy(onboarded = true, profileSet = true, profile = profile, player = s.player.copy(name = name.ifBlank { "Ascendant" }))
        if (existing == null) s = s.copy(player = s.player.copy(hp = maxHp(s.player)))
        val (ds, hs, ts) = planFor(profile)
        val have = (s.dailies.map { it.name } + s.habits.map { it.name } + s.todos.filter { !it.done }.map { it.name }).map { it.lowercase() }.toSet()
        ds.filter { it.name.lowercase() !in have && (it.kind == null || s.dailies.none { o -> o.kind == it.kind }) }.forEach { s = addDaily(s, it) }
        // A redo updates the existing train / weigh-in quests to the new schedule.
        s = s.copy(dailies = s.dailies.map { o ->
            val n = ds.find { it.kind != null && it.kind == o.kind }
            if (n != null) o.copy(name = n.name, days = n.days, reminder = n.reminder) else o
        })
        hs.filter { it.name.lowercase() !in have }.forEach { s = addHabit(s, it) }
        ts.filter { it.name.lowercase() !in have }.forEach { s = addTodo(s, it) }
        if (s.rewards.isEmpty()) {
            s = addReward(s, Reward(0, "One episode of a show", 20))
            s = addReward(s, Reward(0, "Cheat meal", 80))
            s = addReward(s, Reward(0, "New game or book", 300))
        }
        if (startKg != null) s = s.copy(weighIns = (s.weighIns.filter { it.day != today } + WeighIn(today, startKg)).sortedBy { it.day })
        return s
    }
}
