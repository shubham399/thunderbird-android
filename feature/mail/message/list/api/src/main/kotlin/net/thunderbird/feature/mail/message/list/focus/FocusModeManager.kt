package net.thunderbird.feature.mail.message.list.focus

import kotlinx.coroutines.flow.StateFlow

/** Focus until the user turns it off. */
const val FOCUS_UNTIL_TURNED_OFF = Long.MAX_VALUE

/**
 * Focus mode shows and notifies only personal mail until [focusUntil] (epoch millis).
 * A value in the past, such as 0, means focus mode is off.
 */
interface FocusModeManager {
    val focusUntil: StateFlow<Long>

    fun start(untilEpochMillis: Long)

    fun stop()
}

fun FocusModeManager.isActive(nowEpochMillis: Long): Boolean = nowEpochMillis < focusUntil.value
