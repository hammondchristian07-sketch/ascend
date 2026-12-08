package com.ascend.app.data

import kotlinx.serialization.Serializable

@Serializable
enum class Stat(val label: String, val hint: String) {
    STR("STR", "Workout XP bonus"),
    VIT("VIT", "Max HP, less damage"),
    AGI("AGI", "Gold bonus"),
    INT("INT", "Quest XP bonus"),
    SEN("SEN", "Critical chance"),
}

@Serializable
enum class Difficulty(val label: String, val xp: Int, val damage: Int) {
    EASY("Easy", 10, 4),
    NORMAL("Normal", 20, 7),
    HARD("Hard", 35, 10),
}

@Serializable
enum class WorkoutType(val label: String, val stat: Stat) {
    STRENGTH("Strength", Stat.STR),
    CARDIO("Cardio", Stat.VIT),
    MOBILITY("Mobility", Stat.AGI),
    SPORT("Sport", Stat.SEN),
    OTHER("Other", Stat.INT),
}

@Serializable
enum class Intensity(val label: String, val mult: Double) {
    LIGHT("Light", 0.8),
    MODERATE("Mod", 1.2),
    HARD("Hard", 1.6),
}

@Serializable
enum class Rank(val letter: String, val minLevel: Int, val title: String) {
    E("E", 1, "The Awakened"),
    D("D", 10, "Iron Will"),
    C("C", 20, "Unbroken"),
    B("B", 35, "Vanguard"),
    A("A", 50, "Ascendant"),
    S("S", 75, "Sovereign");

    fun next(): Rank? = entries.getOrNull(ordinal + 1)
}

@Serializable
data class Daily(
    val id: Long,
    val name: String,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val stat: Stat = Stat.VIT,
    /** 1 = Monday … 7 = Sunday */
    val days: Set<Int> = (1..7).toSet(),
    /** minutes after midnight, or null for no reminder */
    val reminder: Int? = null,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    /** epoch day it was last completed */
    val doneDay: Long = -1,
    val lastAwardXp: Int = 0,
    val lastAwardGold: Int = 0,
    /** Special behaviour, e.g. "weigh_in" opens the weight dialog instead of checking off. */
    val kind: String? = null,
)

@Serializable
data class Habit(
    val id: Long,
    val name: String,
    val good: Boolean = true,
    val bad: Boolean = false,
    val difficulty: Difficulty = Difficulty.EASY,
    val stat: Stat = Stat.VIT,
    val plus: Int = 0,
    val minus: Int = 0,
)

@Serializable
data class Todo(
    val id: Long,
    val name: String,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val stat: Stat = Stat.INT,
    val dueDay: Long? = null,
    val done: Boolean = false,
    val doneDay: Long? = null,
)

@Serializable
data class Workout(
    val id: Long,
    val day: Long,
    val type: WorkoutType,
    val minutes: Int,
    val intensity: Intensity,
    val note: String = "",
    val xp: Int = 0,
)

@Serializable
data class Reward(val id: Long, val name: String, val price: Int)

@Serializable
data class DayRecord(
    val day: Long,
    val xp: Int = 0,
    val workoutMinutes: Int = 0,
    val workouts: Int = 0,
    val dailiesDone: Int = 0,
    val dailiesDue: Int = 0,
    val tasksDone: Int = 0,
)

@Serializable
data class PenaltyQuest(
    val issuedDay: Long,
    val missed: Int,
    val workoutDone: Boolean = false,
)

@Serializable
data class RankTrial(
    val target: Rank,
    val startDay: Long,
    val workouts: Int = 0,
    val perfectDays: Int = 0,
) {
    val workoutsNeeded get() = 3 + target.ordinal * 2
    val perfectNeeded get() = 2 + target.ordinal
    val lengthDays get() = 7
}

@Serializable
data class Player(
    val name: String = "Ascendant",
    val level: Int = 1,
    val xp: Int = 0,
    val hp: Int = 50,
    val gold: Int = 0,
    val points: Int = 0,
    val stats: Map<Stat, Int> = Stat.entries.associateWith { 1 },
    val rank: Rank = Rank.E,
    val shields: Int = 0,
)

@Serializable
enum class Units { IMPERIAL, METRIC }

@Serializable
enum class WeightGoal(val label: String) {
    LOSE("Lose weight"), MAINTAIN("Maintain"), GAIN("Gain weight"), MUSCLE("Build muscle"), NONE("No weight goal")
}

@Serializable
enum class Focus(val label: String) {
    STRENGTH("Strength"), CARDIO("Cardio"), FLEXIBILITY("Flexibility"), SLEEP("Sleep"),
    HYDRATION("Hydration"), NUTRITION("Nutrition"), MIND("Mind"), LEARNING("Learning"),
}

@Serializable
enum class Mode(val label: String, val desc: String, val damageMult: Double, val penaltyAt: Int, val penaltyDamage: Int) {
    CASUAL("Casual", "Half damage. Penalty Quests only after 3 misses.", 0.5, 3, 8),
    STANDARD("Standard", "The balance most people want.", 1.0, 2, 15),
    HARDCORE("Hardcore", "1.5× damage. A single miss triggers a Penalty Quest.", 1.5, 1, 25),
}

@Serializable
data class Profile(
    val units: Units = Units.IMPERIAL,
    val heightCm: Double? = null,
    val age: Int? = null,
    val startWeightKg: Double? = null,
    val goal: WeightGoal = WeightGoal.NONE,
    val targetWeightKg: Double? = null,
    val targetDay: Long? = null,
    val trainingDays: Set<Int> = setOf(1, 3, 5),
    val sessionMinutes: Int = 45,
    val focus: Set<Focus> = setOf(Focus.STRENGTH, Focus.SLEEP, Focus.HYDRATION),
    val wake: Int = 7 * 60,
    val bed: Int = 23 * 60,
    val waterGlasses: Int = 8,
    val breakHabits: List<String> = emptyList(),
    val mode: Mode = Mode.STANDARD,
    val weighInDay: Int = 7,
    val goalReachedDay: Long? = null,
)

@Serializable
data class WeighIn(val day: Long, val kg: Double)

@Serializable
data class GameState(
    val version: Int = 1,
    val player: Player = Player(),
    val dailies: List<Daily> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val todos: List<Todo> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val rewards: List<Reward> = emptyList(),
    val history: List<DayRecord> = emptyList(),
    val penalty: PenaltyQuest? = null,
    val trial: RankTrial? = null,
    val lastProcessedDay: Long = -1,
    val eveningReminder: Int? = 21 * 60,
    val statProgress: Map<Stat, Int> = emptyMap(),
    val nextId: Long = 1,
    val onboarded: Boolean = false,
    val profile: Profile = Profile(),
    /** false for saves made before personal setup existed: they get the setup once, keeping progress */
    val profileSet: Boolean = false,
    val weighIns: List<WeighIn> = emptyList(),
    /** epoch day of the Monday whose weekly training bonus was already paid */
    val weeklyBonusWeek: Long = -1,
)
