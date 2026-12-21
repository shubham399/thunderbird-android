package net.thunderbird.feature.mail.message.list.filter

import kotlinx.coroutines.flow.StateFlow

/**
 * A user filter that runs on inbox mail in every account.
 *
 * @property field What the filter looks at.
 * @property text Text to look for, ignoring case. For [Field.Tag] it is a tag or group name, like `NEWSLETTER`.
 * @property label The label to add when [action] is [Action.AddLabel].
 */
data class MessageFilter(
    val id: String,
    val field: Field,
    val text: String,
    val action: Action,
    val label: String = "",
) {
    enum class Field { Sender, Recipient, Subject, Tag }

    enum class Action { MoveToTrash, AddLabel }

    /**
     * @param senders From addresses.
     * @param recipients To and Cc addresses.
     * @param tags Automatic tag names and the smart inbox group name, like `IMPORTANT` or `NEWSLETTER`.
     */
    fun matches(senders: List<String>, recipients: List<String>, subject: String?, tags: Set<String>): Boolean {
        val needle = text.trim()
        if (needle.isEmpty()) return false
        return when (field) {
            Field.Sender -> senders.any { it.contains(needle, ignoreCase = true) }
            Field.Recipient -> recipients.any { it.contains(needle, ignoreCase = true) }
            Field.Subject -> subject.orEmpty().contains(needle, ignoreCase = true)
            Field.Tag -> tags.any { it.equals(needle, ignoreCase = true) }
        }
    }
}

/** Stores the user's filters. */
interface MessageFilterRepository {
    val filters: StateFlow<List<MessageFilter>>

    fun save(filters: List<MessageFilter>)
}
