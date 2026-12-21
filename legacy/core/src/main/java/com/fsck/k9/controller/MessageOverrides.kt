package com.fsck.k9.controller

import com.fsck.k9.mail.MessageLabels
import android.content.ContentValues
import app.k9mail.legacy.mailstore.MessageListRepository
import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.mail.Address
import com.fsck.k9.mail.MessageCategory
import com.fsck.k9.mail.MessageTag
import com.fsck.k9.mail.MessageTagger
import com.fsck.k9.mailstore.LocalStoreProvider
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.message.list.filter.SenderCategoryRepository
import net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi

private const val WHERE_MESSAGE = "folder_id = ? AND uid = ?"

/**
 * Saves the smart inbox group and tags the user picks by hand. Stored on the device only.
 * Call from a background thread.
 */
class MessageOverrides(
    private val localStoreProvider: LocalStoreProvider,
    private val messageListRepository: MessageListRepository,
    private val senderCategoryRepository: SenderCategoryRepository,
    private val accountManager: LegacyAccountManager,
) {
    fun setCategory(messages: List<MessageReference>, category: MessageCategory) {
        update(messages, ContentValues().apply { put("user_category", category.name) })
    }

    /** Puts all future and current mail from the senders of [messages] in [category]. */
    fun setCategoryForSenders(messages: List<MessageReference>, category: MessageCategory) {
        messages.mapNotNull { senderOf(it) }.distinct().forEach { address ->
            senderCategoryRepository.set(address, category.toUiCategory())
        }
        setCategory(messages, category)
        accountManager.findAll().forEach { messageListRepository.notifyMessageListChanged(it.id) }
    }

    /** Replaces the tags of [messages]. An empty set means "no tags", not "automatic tags". */
    fun setTags(messages: List<MessageReference>, tags: Set<MessageTag>) {
        update(messages, ContentValues().apply { put("user_tags", tags.joinToString(",") { it.name }) })
    }

    /** Replaces the custom tags (stored as labels) of [messages]. */
    fun setLabels(messages: List<MessageReference>, labels: List<String>) {
        update(messages, ContentValues().apply { put("labels", MessageLabels.encode(labels)) })
    }

    fun labelsOf(message: MessageReference): List<String> = query(message, "labels") { cursor ->
        MessageLabels.decode(cursor.getString(0))
    }.orEmpty()

    /** Renames a custom tag on every message in every account, or removes it when [newName] is null. */
    fun renameLabelEverywhere(oldName: String, newName: String?) {
        accountManager.findAll().forEach { account ->
            localStoreProvider.getInstance(account.id).database.execute(true) { db ->
                db.query("messages", arrayOf("id", "labels"), "labels IS NOT NULL", null, null, null, null)
                    .use { cursor ->
                        while (cursor.moveToNext()) {
                            val labels = MessageLabels.decode(cursor.getString(1))
                            if (oldName !in labels) continue
                            val renamed = labels.mapNotNull { if (it == oldName) newName else it }
                            val values = ContentValues().apply { put("labels", MessageLabels.encode(renamed)) }
                            db.update("messages", values, "id = ?", arrayOf(cursor.getLong(0).toString()))
                        }
                    }
            }
            messageListRepository.notifyMessageListChanged(account.id)
        }
    }

    /** The tags [message] shows now. */
    fun tagsOf(message: MessageReference): Set<MessageTag> = query(message, "user_tags", "tags") { cursor ->
        MessageTagger.decode(if (cursor.isNull(0)) cursor.getString(1) else cursor.getString(0))
    }.orEmpty()

    private fun senderOf(message: MessageReference): String? = query(message, "sender_list") { cursor ->
        Address.unpack(cursor.getString(0)).firstOrNull()?.address
    }

    private fun update(messages: List<MessageReference>, values: ContentValues) {
        messages.groupBy { it.accountId }.forEach { (accountId, accountMessages) ->
            localStoreProvider.getInstance(accountId).database.execute(true) { db ->
                accountMessages.forEach { db.update("messages", values, WHERE_MESSAGE, it.whereArgs()) }
            }
            messageListRepository.notifyMessageListChanged(accountId)
        }
    }

    private fun <T> query(message: MessageReference, vararg columns: String, read: (android.database.Cursor) -> T): T? =
        localStoreProvider.getInstance(message.accountId).database.execute(false) { db ->
            db.query("messages", columns, WHERE_MESSAGE, message.whereArgs(), null, null, null).use { cursor ->
                if (cursor.moveToFirst()) read(cursor) else null
            }
        }
}

private fun MessageReference.whereArgs() = arrayOf(LegacyFolderIdFactory.toLegacyId(folderId).toString(), uid)

private fun MessageCategory.toUiCategory() = when (this) {
    MessageCategory.PERSONAL -> MessageItemUi.Category.Personal
    MessageCategory.NOTIFICATION -> MessageItemUi.Category.Notification
    MessageCategory.NEWSLETTER -> MessageItemUi.Category.Newsletter
}
