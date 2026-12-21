package net.thunderbird.feature.mail.message.list.internal.focus

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import net.thunderbird.core.preference.storage.StorageProvider
import net.thunderbird.feature.mail.message.list.focus.FocusModeManager

private const val KEY_FOCUS_UNTIL = "focusModeUntil"

internal class DefaultFocusModeManager(
    private val storageProvider: StorageProvider,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob()),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : FocusModeManager {
    private val state = MutableStateFlow(storageProvider.storage.getLong(KEY_FOCUS_UNTIL, 0L))
    override val focusUntil: StateFlow<Long> = state.asStateFlow()

    override fun start(untilEpochMillis: Long) = save(untilEpochMillis)

    override fun stop() = save(0L)

    private fun save(value: Long) {
        state.value = value
        scope.launch(ioDispatcher) {
            storageProvider.createStorageEditor().putLong(KEY_FOCUS_UNTIL, value).commit()
        }
    }
}
