package app.gymtracker.domain

import kotlinx.serialization.Serializable
import java.time.LocalDateTime

/** The optional reminder to step on the scale: at `minute` of the day, on `days` (1 is Monday). */
@Serializable
data class WeighIn(val enabled: Boolean = false, val minute: Int = 8 * 60, val days: List<Int> = (1..7).toList()) {
    /** The next time it is due after `now`; null when it never is. */
    fun next(now: LocalDateTime): LocalDateTime? = if (!enabled) null else
        (0L..7L).map { now.toLocalDate().plusDays(it) }.filter { it.dayOfWeek.value in days }.map { it.atTime(minute / 60, minute % 60) }.firstOrNull { it > now }
}
