package com.fsck.k9.ui.settings.filters

import net.thunderbird.feature.mail.message.list.filter.MessageTagRepository
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.fsck.k9.controller.MessageFilterProcessor
import com.fsck.k9.controller.MessagingController
import com.fsck.k9.ui.R
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.feature.mail.message.list.filter.MessageFilterRepository
import org.koin.android.ext.android.inject

/**
 * Lets users add and remove filters, and run them once on mail already in their inboxes.
 */
class MessageFiltersFragment : Fragment() {
    private val filterRepository: MessageFilterRepository by inject()
    private val filterProcessor: MessageFilterProcessor by inject()
    private val tagRepository: MessageTagRepository by inject()
    private val messagingController: MessagingController by inject()
    private val themeProvider: FeatureThemeProvider by inject()

    private var runResult by mutableStateOf<String?>(null)
    private var isRunning by mutableStateOf(false)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                themeProvider.WithTheme {
                    val filters by filterRepository.filters.collectAsState()
                    MessageFiltersScreen(
                        filters = filters.toImmutableList(),
                        runResult = runResult,
                        isRunning = isRunning,
                        onAdd = { filter ->
                            filterRepository.save(filters + filter)
                            if (filter.label.isNotEmpty()) tagRepository.addCustomTag(filter.label)
                        },
                        onRemove = { filter -> filterRepository.save(filters - filter) },
                        onRunNow = ::runNow,
                    )
                }
            }
        }
    }

    private fun runNow() {
        isRunning = true
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { filterProcessor.applyToAllInboxes() }
            if (result.toTrash.isNotEmpty()) messagingController.deleteMessages(result.toTrash)
            runResult = getString(R.string.message_filters_run_result, result.labeled, result.toTrash.size)
            isRunning = false
        }
    }
}
