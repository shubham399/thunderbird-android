package net.thunderbird.feature.mail.message.list.internal.filter

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.thunderbird.core.preference.storage.StorageProvider
import net.thunderbird.feature.mail.message.list.filter.MessageTagRepository

private const val KEY_CUSTOM_TAGS = "customTags"
private const val KEY_HIDDEN_DEFAULT_TAGS = "hiddenDefaultTags"
private const val SEPARATOR = '\u001F'

internal class DefaultMessageTagRepository(
    private val storageProvider: StorageProvider,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob()),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MessageTagRepository {
    private val custom = MutableStateFlow(decode(storageProvider.storage.getStringOrNull(KEY_CUSTOM_TAGS)))
    private val hidden =
        MutableStateFlow(decode(storageProvider.storage.getStringOrNull(KEY_HIDDEN_DEFAULT_TAGS)).toSet())

    override val customTags: StateFlow<List<String>> = custom.asStateFlow()
    override val hiddenDefaultTags: StateFlow<Set<String>> = hidden.asStateFlow()

    override fun addCustomTag(name: String) {
        val clean = clean(name)
        if (clean.isEmpty() || custom.value.any { it.equals(clean, ignoreCase = true) }) return
        custom.update { it + clean }
        save(KEY_CUSTOM_TAGS, custom.value)
    }

    override fun removeCustomTag(name: String) {
        custom.update { it - name }
        save(KEY_CUSTOM_TAGS, custom.value)
    }

    override fun renameCustomTag(oldName: String, newName: String) {
        val clean = clean(newName)
        if (clean.isEmpty() || custom.value.any { it != oldName && it.equals(clean, ignoreCase = true) }) return
        custom.update { tags -> tags.map { if (it == oldName) clean else it } }
        save(KEY_CUSTOM_TAGS, custom.value)
    }

    override fun setDefaultTagHidden(name: String, hidden: Boolean) {
        this.hidden.update { if (hidden) it + name else it - name }
        save(KEY_HIDDEN_DEFAULT_TAGS, this.hidden.value.toList())
    }

    private fun save(key: String, values: List<String>) {
        val encoded = encode(values)
        scope.launch(ioDispatcher) {
            storageProvider.createStorageEditor().putString(key, encoded).commit()
        }
    }

    internal companion object {
        fun clean(name: String): String = name.filterNot { it == SEPARATOR || it == '\u001E' }.trim()

        fun encode(values: List<String>): String = values.joinToString(SEPARATOR.toString())

        fun decode(value: String?): List<String> = value.orEmpty().split(SEPARATOR).filter { it.isNotEmpty() }
    }
}
