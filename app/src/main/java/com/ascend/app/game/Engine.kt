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
    fun damageFor(p: Player, d: Difficulty) = max(1, d.damage - stat(p, Stat.VIT) / 4)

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
                hurt += damageFor(s.player, d.difficulty)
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
        val pq = s.penalty
        if (pq != null && pq.issuedDay < today) {
            pendingEvents += SysEvent(Tone.DANGER, "WARNING", "Penalty Quest failed", "−$PENALTY_DAMAGE HP.")
            s = damage(s.copy(penalty = null), PENALTY_DAMAGE)
        }
        if (unshielded >= 2) {
            s = s.copy(penalty = PenaltyQuest(today, unshielded))
            pendingEvents += SysEvent(
                Tone.DANGER, "WARNING", "PENALTY QUEST",
                "$unshielded dailies left undone yesterday. −$hurt HP.\nClear a $PENALTY_MINUTES-minute workout and every daily before midnight, or take $PENALTY_DAMAGE more damage.",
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
        val dmg = damageFor(s0.player, h.difficulty)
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

    fun starter(name: String): GameState {
        var s = GameState(player = Player(name = name.ifBlank { "Ascendant" }), onboarded = true, lastProcessedDay = today())
        s = s.copy(player = s.player.copy(hp = maxHp(s.player)))
        s = addDaily(s, Daily(0, "Drink 8 glasses of water", Difficulty.EASY, Stat.VIT, reminder = 9 * 60))
        s = addDaily(s, Daily(0, "50 push-ups", Difficulty.NORMAL, Stat.STR))
        s = addDaily(s, Daily(0, "Stretch 10 minutes", Difficulty.EASY, Stat.AGI))
        s = addDaily(s, Daily(0, "Read 20 pages", Difficulty.NORMAL, Stat.INT, reminder = 21 * 60))
        s = addHabit(s, Habit(0, "Choose water over soda", good = true, bad = true))
        s = addHabit(s, Habit(0, "Take the stairs", good = true, bad = false))
        s = addHabit(s, Habit(0, "Doomscrolling past midnight", good = false, bad = true, difficulty = Difficulty.NORMAL))
        s = addTodo(s, Todo(0, "Plan this week's workouts", Difficulty.EASY))
        s = addReward(s, Reward(0, "One episode of a show", 20))
        s = addReward(s, Reward(0, "Cheat meal", 80))
        s = addReward(s, Reward(0, "New game or book", 300))
        return s
    }
}
