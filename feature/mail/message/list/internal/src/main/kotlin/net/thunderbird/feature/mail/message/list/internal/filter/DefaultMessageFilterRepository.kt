package net.thunderbird.feature.mail.message.list.internal.filter

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import net.thunderbird.core.preference.storage.StorageProvider
import net.thunderbird.feature.mail.message.list.filter.MessageFilter
import net.thunderbird.feature.mail.message.list.filter.MessageFilterRepository

private const val KEY_FILTERS = "messageFilters"

internal class DefaultMessageFilterRepository(
    private val storageProvider: StorageProvider,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob()),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MessageFilterRepository {
    private val state =
        MutableStateFlow(MessageFilterCodec.decode(storageProvider.storage.getStringOrNull(KEY_FILTERS)))
    override val filters: StateFlow<List<MessageFilter>> = state.asStateFlow()

    override fun save(filters: List<MessageFilter>) {
        state.value = filters
        scope.launch(ioDispatcher) {
            storageProvider.createStorageEditor().putString(KEY_FILTERS, MessageFilterCodec.encode(filters)).commit()
        }
    }
}

/** One filter per line; fields split by the ASCII unit separator, which users can't type. */
internal object MessageFilterCodec {
    private const val FIELD_SEPARATOR = '\u001F'
    private const val FILTER_SEPARATOR = '\u001E'
    private const val FIELD_COUNT = 5

    fun encode(filters: List<MessageFilter>): String = filters.joinToString(FILTER_SEPARATOR.toString()) { filter ->
        listOf(filter.id, filter.field.name, filter.text.clean(), filter.action.name, filter.label.clean())
            .joinToString(FIELD_SEPARATOR.toString())
    }

    fun decode(value: String?): List<MessageFilter> = value.orEmpty().split(FILTER_SEPARATOR).mapNotNull { line ->
        val parts = line.split(FIELD_SEPARATOR)
        if (parts.size != FIELD_COUNT) return@mapNotNull null
        val (id, fieldName, text) = parts
        val (actionName, label) = parts.drop(FIELD_COUNT - 2)
        MessageFilter(
            id = id,
            field = MessageFilter.Field.entries.firstOrNull { it.name == fieldName } ?: return@mapNotNull null,
            text = text,
            action = MessageFilter.Action.entries.firstOrNull { it.name == actionName } ?: return@mapNotNull null,
            label = label,
        )
    }

    private fun String.clean() = filterNot { it == FIELD_SEPARATOR || it == FILTER_SEPARATOR }
}
