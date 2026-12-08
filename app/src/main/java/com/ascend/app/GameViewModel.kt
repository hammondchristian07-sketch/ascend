package com.ascend.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.ascend.app.data.*
import com.ascend.app.game.Engine
import com.ascend.app.game.Result
import com.ascend.app.game.SysEvent
import com.ascend.app.notify.Reminders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()

    private val _state = MutableStateFlow(Store.load(app))
    val state: StateFlow<GameState> = _state.asStateFlow()

    /** Big System pop-ups waiting to be confirmed, oldest first. */
    private val _popups = MutableStateFlow<List<SysEvent>>(emptyList())
    val popups: StateFlow<List<SysEvent>> = _popups.asStateFlow()

    /** Small toasts, newest last. */
    private val _toasts = MutableStateFlow<List<Pair<Long, SysEvent>>>(emptyList())
    val toasts: StateFlow<List<Pair<Long, SysEvent>>> = _toasts.asStateFlow()
    private var toastId = 0L

    init { refresh() }

    /** Runs the midnight check. Called on start and whenever the app comes back to the front. */
    fun refresh() {
        if (!_state.value.onboarded) return
        apply(Engine.rollover(_state.value))
    }

    private fun apply(r: Result, reschedule: Boolean = false) {
        _state.value = r.state
        Store.save(ctx, r.state)
        val (big, small) = r.events.partition { it.big }
        if (big.isNotEmpty()) _popups.value = _popups.value + big
        if (small.isNotEmpty()) _toasts.value = (_toasts.value + small.map { (++toastId) to it }).takeLast(3)
        if (reschedule) Reminders.scheduleAll(ctx, r.state)
    }

    private fun set(s: GameState, reschedule: Boolean = false) = apply(Result(s), reschedule)

    fun dismissPopup() { _popups.value = _popups.value.drop(1) }
    fun dismissToast(id: Long) { _toasts.value = _toasts.value.filter { it.first != id } }

    /** Finishes first-launch setup, or a redo from Settings (which keeps all progress). */
    fun finishSetup(name: String, profile: Profile, startKg: Double?, evening: Int?) {
        val cur = _state.value
        val s = Engine.applySetup(if (cur.onboarded) cur else null, name, profile, startKg).copy(eveningReminder = evening)
        set(s, reschedule = true)
    }

    fun logWeight(kg: Double) = apply(Engine.logWeight(_state.value, kg))

    fun toggleDaily(id: Long) = apply(Engine.toggleDaily(_state.value, id))
    fun habitPlus(id: Long) = apply(Engine.habitPlus(_state.value, id))
    fun habitMinus(id: Long) = apply(Engine.habitMinus(_state.value, id))
    fun completeTodo(id: Long) = apply(Engine.completeTodo(_state.value, id))
    fun logWorkout(t: WorkoutType, m: Int, i: Intensity, note: String) = apply(Engine.logWorkout(_state.value, t, m, i, note))
    fun deleteWorkout(id: Long) = set(Engine.deleteWorkout(_state.value, id))
    fun spendPoint(stat: Stat) = set(Engine.spendPoint(_state.value, stat))
    fun buyItem(item: Engine.Item) = apply(Engine.buyItem(_state.value, item))
    fun buyReward(id: Long) = apply(Engine.buyReward(_state.value, id))

    fun saveDaily(d: Daily) {
        val s = _state.value
        set(if (d.id == 0L) Engine.addDaily(s, d) else s.copy(dailies = s.dailies.map { if (it.id == d.id) d else it }), reschedule = true)
    }
    fun deleteDaily(id: Long) = set(_state.value.copy(dailies = _state.value.dailies.filter { it.id != id }), reschedule = true)

    fun saveHabit(h: Habit) {
        val s = _state.value
        set(if (h.id == 0L) Engine.addHabit(s, h) else s.copy(habits = s.habits.map { if (it.id == h.id) h else it }))
    }
    fun deleteHabit(id: Long) = set(_state.value.copy(habits = _state.value.habits.filter { it.id != id }))

    fun saveTodo(t: Todo) {
        val s = _state.value
        set(if (t.id == 0L) Engine.addTodo(s, t) else s.copy(todos = s.todos.map { if (it.id == t.id) t else it }))
    }
    fun deleteTodo(id: Long) = set(_state.value.copy(todos = _state.value.todos.filter { it.id != id }))
    fun clearDoneTodos() = set(_state.value.copy(todos = _state.value.todos.filter { !it.done }))

    fun saveReward(r: Reward) {
        val s = _state.value
        set(if (r.id == 0L) Engine.addReward(s, r) else s.copy(rewards = s.rewards.map { if (it.id == r.id) r else it }))
    }
    fun deleteReward(id: Long) = set(_state.value.copy(rewards = _state.value.rewards.filter { it.id != id }))

    fun rename(name: String) = set(_state.value.copy(player = _state.value.player.copy(name = name.ifBlank { "Ascendant" })))
    fun setEveningReminder(minutes: Int?) = set(_state.value.copy(eveningReminder = minutes), reschedule = true)

    fun exportText(): String = Store.export(_state.value)
    fun importText(text: String): Boolean {
        val s = Store.import(text) ?: return false
        set(s, reschedule = true)
        return true
    }
}
