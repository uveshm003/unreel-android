package io.github.uveshm003.unreel.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.uveshm003.unreel.core.common.result.Outcome
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

data class FeedDay(val date: LocalDate, val exits: Int, val viewingMillis: Long)
data class ProtectionSummary(val window: FocusWindow = FocusWindow(), val days: List<FeedDay> = emptyList())

class ProtectionActivity @Inject constructor(private val store: DataStore<Preferences>, private val clock: Clock) {
    private val lock = CommitmentLock(store, clock)
    private val enabledKey = booleanPreferencesKey("focus_enabled")
    private val startKey = intPreferencesKey("focus_start_seconds")
    private val endKey = intPreferencesKey("focus_end_seconds")
    private val daysKey = stringSetPreferencesKey("focus_start_days")
    fun summaries(dates: Flow<LocalDate>) = observeDays(dates, ::read)

    fun dayTotals(dates: Flow<LocalDate>) = observeDays(dates, ::readDay)

    private fun <T> observeDays(dates: Flow<LocalDate>, readValue: (Preferences, LocalDate) -> T): Flow<T> =
        dates.distinctUntilChanged().flatMapLatest { date ->
            store.data.onStart { retainedPreferences(date) }.map { readValue(it, date) }
        }.distinctUntilChanged()

    val window = store.data.map(::readWindow).distinctUntilChanged()

    suspend fun setEnabled(value: Boolean) = editWindow { it.copy(enabled = value) }

    suspend fun setDays(days: Set<DayOfWeek>): Outcome<Unit, ProtectionChangeError> {
        require(days.isNotEmpty())
        return editWindow { it.copy(days = days) }
    }

    suspend fun setTime(start: Boolean, time: LocalTime) = editWindow {
        val stored = time.withNano(0)
        if (start) it.copy(start = stored) else it.copy(end = stored)
    }

    private suspend fun editWindow(change: (FocusWindow) -> FocusWindow): Outcome<Unit, ProtectionChangeError> {
        var result: Outcome<Unit, ProtectionChangeError> = Outcome.Success(Unit)
        store.edit { prefs ->
            val previous = readWindow(prefs)
            val next = change(previous)
            if (lock.isLocked(prefs) && !next.covers(previous)) {
                result = Outcome.Failure(ProtectionChangeError.CommitmentLocked)
            } else {
                prefs[enabledKey] = next.enabled
                prefs[startKey] = next.start.toSecondOfDay()
                prefs[endKey] = next.end.toSecondOfDay()
                prefs[daysKey] = next.days.mapTo(mutableSetOf()) { it.name }
            }
        }
        return result
    }

    suspend fun snapshot(): ProtectionSummary {
        val today = today()
        return read(retainedPreferences(today), today)
    }
    fun now(): ZonedDateTime = ZonedDateTime.now(clock)
    fun today(): LocalDate = LocalDate.now(clock)

    suspend fun record(date: LocalDate, millis: Long = 0L, exits: Int = 0) =
        record(listOf(FeedDay(date, exits, millis)))

    /** Commit all parts of a checkpoint together, including a session that crosses local midnight. */
    suspend fun record(days: Collection<FeedDay>) {
        require(days.all { it.viewingMillis >= 0 && it.exits >= 0 })
        store.edit { prefs ->
            val cutoff = today().minusDays(WEEK - 1L)
            prefs.removeExpired(cutoff)
            for (day in days) {
                if (day.date < cutoff) continue
                val timeKey = duration(day.date)
                val countKey = count(day.date)
                if (day.viewingMillis > 0) prefs[timeKey] = (prefs[timeKey] ?: 0L) + day.viewingMillis
                if (day.exits > 0) prefs[countKey] = (prefs[countKey] ?: 0) + day.exits
            }
        }
    }

    private suspend fun retainedPreferences(date: LocalDate): Preferences {
        val prefs = store.data.first()
        val cutoff = date.minusDays(WEEK - 1L)
        if (prefs.asMap().keys.none { it.isOlderThan(cutoff) }) return prefs
        return store.edit { it.removeExpired(cutoff) }
    }

    private fun MutablePreferences.removeExpired(cutoff: LocalDate) {
        asMap().keys.filter { it.isOlderThan(cutoff) }.forEach { remove(it) }
    }

    private fun Preferences.Key<*>.isOlderThan(cutoff: LocalDate): Boolean {
        if (!name.startsWith(PREFIX)) return false
        val day = name.substring(PREFIX.length).substringBefore('_').toLongOrNull()
        return day != null && day < cutoff.toEpochDay()
    }

    private fun readWindow(prefs: Preferences): FocusWindow {
        val defaults = FocusWindow()
        return FocusWindow(
            prefs[enabledKey] ?: false,
            prefs[startKey]?.let { LocalTime.ofSecondOfDay(it.toLong()) } ?: defaults.start,
            prefs[endKey]?.let { LocalTime.ofSecondOfDay(it.toLong()) } ?: defaults.end,
            prefs[daysKey]?.let { names -> defaults.days.filterTo(mutableSetOf()) { it.name in names } }
                ?: defaults.days,
        )
    }

    private fun read(prefs: Preferences, today: LocalDate) = ProtectionSummary(
        readWindow(prefs),
        (0 until WEEK).map { readDay(prefs, today.minusDays(it.toLong())) },
    )

    private fun readDay(prefs: Preferences, day: LocalDate) =
        FeedDay(day, prefs[count(day)] ?: 0, prefs[duration(day)] ?: 0L)

    private fun duration(day: LocalDate) = longPreferencesKey("${PREFIX}${day.toEpochDay()}_ms")
    private fun count(day: LocalDate) = intPreferencesKey("${PREFIX}${day.toEpochDay()}_exits")

    private companion object {
        const val WEEK = 7
        const val PREFIX = "shorts_day_"
    }
}
