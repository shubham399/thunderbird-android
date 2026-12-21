package com.fsck.k9.controller

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import app.k9mail.legacy.mailstore.MessageListRepository
import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.mail.Address
import com.fsck.k9.mail.MessageCategory
import com.fsck.k9.mail.MessageLabels
import com.fsck.k9.mail.MessageTagger
import com.fsck.k9.mailstore.LocalStoreProvider
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.message.list.filter.MessageFilter
import net.thunderbird.feature.mail.message.list.filter.MessageFilterRepository

private const val TAG = "MessageFilterProcessor"

/**
 * Runs the user's filters on inbox mail: adds labels in the local database and picks mail to move to Trash.
 *
 * Mail is only picked for Trash when the account has a Trash folder, so a filter never deletes mail outright.
 */
class MessageFilterProcessor(
    private val filterRepository: MessageFilterRepository,
    private val localStoreProvider: LocalStoreProvider,
    private val accountManager: LegacyAccountManager,
    private val messageListRepository: MessageListRepository,
    private val logger: Logger,
) {
    /** Result of a run: how many messages got a new label, and which ones to move to Trash. */
    data class Result(val labeled: Int, val toTrash: List<MessageReference>)

    /** Runs the filters on one new message. Returns true when it should be moved to Trash. */
    fun applyToNewMessage(account: LegacyAccount, folderId: FolderId, messageId: Long): Boolean {
        val filters = filterRepository.filters.value
        if (filters.isEmpty() || folderId != account.inboxFolderId) return false
        return run(account, filters, messageId).toTrash.isNotEmpty()
    }

    /** Runs the filters on all mail already in the inbox of every account. */
    fun applyToAllInboxes(): Result {
        val filters = filterRepository.filters.value
        if (filters.isEmpty()) return Result(labeled = 0, toTrash = emptyList())
        val results = accountManager.findAll().map { account -> run(account, filters, messageId = null) }
        return Result(labeled = results.sumOf { it.labeled }, toTrash = results.flatMap { it.toTrash })
    }

    @Suppress("TooGenericExceptionCaught")
    private fun run(account: LegacyAccount, filters: List<MessageFilter>, messageId: Long?): Result {
        val inboxFolderId = account.inboxFolderId ?: return Result(labeled = 0, toTrash = emptyList())
        val canTrash = account.trashFolderId != null && account.trashFolderId != inboxFolderId
        return try {
            val result = localStoreProvider.getInstance(account.id).database.execute(true) { db ->
                runInDatabase(db, account, inboxFolderId, filters, messageId, canTrash)
            }
            if (result.labeled > 0) messageListRepository.notifyMessageListChanged(account.id)
            result
        } catch (e: Exception) {
            logger.warn(tag = TAG, throwable = e) { "Message filters failed" }
            Result(labeled = 0, toTrash = emptyList())
        }
    }

    @Suppress("LongParameterList")
    private fun runInDatabase(
        db: SQLiteDatabase,
        account: LegacyAccount,
        inboxFolderId: FolderId,
        filters: List<MessageFilter>,
        messageId: Long?,
        canTrash: Boolean,
    ): Result {
        val folderDatabaseId = LegacyFolderIdFactory.toLegacyId(inboxFolderId)
        val selection = "folder_id = ? AND empty = 0 AND deleted = 0" + if (messageId != null) " AND id = ?" else ""
        val args = listOfNotNull(folderDatabaseId.toString(), messageId?.toString()).toTypedArray()
        var labeled = 0
        val toTrash = mutableListOf<MessageReference>()
        db.query("messages", COLUMNS, selection, args, null, null, null).use { cursor ->
            while (cursor.moveToNext()) {
                val matching = filters.filter { it.matches(cursor.toFilterInput()) }
                if (canTrash && matching.any { it.action == MessageFilter.Action.MoveToTrash }) {
                    toTrash.add(MessageReference(account.id, inboxFolderId, cursor.string("uid").orEmpty()))
                } else if (addLabels(db, cursor, matching)) {
                    labeled++
                }
            }
        }
        return Result(labeled, toTrash)
    }

    // Returns true when the message got a label it didn't have yet.
    private fun addLabels(db: SQLiteDatabase, cursor: Cursor, matching: List<MessageFilter>): Boolean {
        val newLabels = matching.filter { it.action == MessageFilter.Action.AddLabel }.map { it.label }
        val oldLabels = MessageLabels.decode(cursor.string("labels"))
        val encoded = MessageLabels.encode(oldLabels + newLabels)
        val changed = newLabels.isNotEmpty() && encoded != MessageLabels.encode(oldLabels)
        if (changed) {
            val values = ContentValues().apply { put("labels", encoded) }
            val id = cursor.getLong(cursor.getColumnIndexOrThrow("id"))
            db.update("messages", values, "id = ?", arrayOf(id.toString()))
        }
        return changed
    }

    private class FilterInput(
        val senders: List<String>,
        val recipients: List<String>,
        val subject: String?,
        val tags: Set<String>,
    )

    private fun MessageFilter.matches(input: FilterInput) =
        matches(input.senders, input.recipients, input.subject, input.tags)

    private fun Cursor.string(column: String): String? = getString(getColumnIndexOrThrow(column))

    private fun Cursor.toFilterInput(): FilterInput {
        val category = string("user_category") ?: string("category") ?: MessageCategory.PERSONAL.name
        return FilterInput(
            senders = Address.unpack(string("sender_list")).flatMap { listOfNotNull(it.address, it.personal) },
            recipients = (Address.unpack(string("to_list")) + Address.unpack(string("cc_list")))
                .mapNotNull { it.address },
            subject = string("subject"),
            tags = MessageTagger.decode(string("user_tags") ?: string("tags")).map { it.name }.toSet() + category,
        )
    }

    private companion object {
        val COLUMNS = arrayOf(
            "id", "uid", "sender_list", "to_list", "cc_list", "subject", "category", "tags", "labels",
            "user_category", "user_tags",
        )
    }
}
