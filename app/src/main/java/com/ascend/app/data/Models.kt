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
)
