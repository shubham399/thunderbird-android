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
import net.thunderbird.feature.mail.message.list.filter.SenderCategoryRepository
import net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi

private const val KEY_SENDER_CATEGORIES = "senderCategories"
private const val FIELD_SEPARATOR = '\u001F'
private const val RULE_SEPARATOR = '\u001E'

internal class DefaultSenderCategoryRepository(
    private val storageProvider: StorageProvider,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob()),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SenderCategoryRepository {
    private val state = MutableStateFlow(decode(storageProvider.storage.getStringOrNull(KEY_SENDER_CATEGORIES)))
    override val rules: StateFlow<Map<String, MessageItemUi.Category>> = state.asStateFlow()

    override fun set(address: String, category: MessageItemUi.Category) {
        val key = address.trim().lowercase().filterNot { it == FIELD_SEPARATOR || it == RULE_SEPARATOR }
        if (key.isEmpty()) return
        state.update { it + (key to category) }
        val encoded = encode(state.value)
        scope.launch(ioDispatcher) {
            storageProvider.createStorageEditor().putString(KEY_SENDER_CATEGORIES, encoded).commit()
        }
    }

    internal companion object {
        fun encode(rules: Map<String, MessageItemUi.Category>): String =
            rules.entries.joinToString(RULE_SEPARATOR.toString()) { "${it.key}$FIELD_SEPARATOR${it.value.name}" }

        fun decode(value: String?): Map<String, MessageItemUi.Category> =
            value.orEmpty().split(RULE_SEPARATOR).mapNotNull { rule ->
                val address = rule.substringBefore(FIELD_SEPARATOR, missingDelimiterValue = "")
                val category = MessageItemUi.Category.entries.firstOrNull {
                    it.name ==
                        rule.substringAfter(FIELD_SEPARATOR)
                }
                if (address.isEmpty() || category == null) null else address to category
            }.toMap()
    }
}
