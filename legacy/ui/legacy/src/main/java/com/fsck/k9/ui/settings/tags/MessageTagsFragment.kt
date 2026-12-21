package com.fsck.k9.ui.settings.tags

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.fsck.k9.controller.MessageOverrides
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.feature.mail.message.list.filter.MessageTagRepository
import org.koin.android.ext.android.inject

/**
 * Lets users switch default tags off, and add, rename and remove their own tags.
 */
class MessageTagsFragment : Fragment() {
    private val tagRepository: MessageTagRepository by inject()
    private val messageOverrides: MessageOverrides by inject()
    private val themeProvider: FeatureThemeProvider by inject()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                themeProvider.WithTheme {
                    val customTags by tagRepository.customTags.collectAsState()
                    val hiddenTags by tagRepository.hiddenDefaultTags.collectAsState()
                    MessageTagsScreen(
                        customTags = customTags.toImmutableList(),
                        hiddenDefaultTags = hiddenTags.toImmutableSet(),
                        onDefaultTagChange = { name, enabled -> tagRepository.setDefaultTagHidden(name, !enabled) },
                        onAdd = tagRepository::addCustomTag,
                        onRename = ::rename,
                        onRemove = ::remove,
                    )
                }
            }
        }
    }

    private fun rename(oldName: String, newName: String) {
        tagRepository.renameCustomTag(oldName, newName)
        val savedName = tagRepository.customTags.value.firstOrNull { it.equals(newName.trim(), ignoreCase = true) }
        if (savedName == null || savedName == oldName) return
        lifecycleScope.launch(Dispatchers.IO) { messageOverrides.renameLabelEverywhere(oldName, savedName) }
    }

    private fun remove(name: String) {
        tagRepository.removeCustomTag(name)
        lifecycleScope.launch(Dispatchers.IO) { messageOverrides.renameLabelEverywhere(name, null) }
    }
}
