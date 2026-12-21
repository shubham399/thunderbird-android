package com.fsck.k9.storage.migrations

import android.database.sqlite.SQLiteDatabase
import com.fsck.k9.mail.Address
import com.fsck.k9.mail.MessageTagger
import com.fsck.k9.mail.internet.MimeHeader
import com.fsck.k9.mail.message.MessageHeaderParser

/**
 * Adds the `tags` column to the `messages` table and fills it from each message's stored headers, subject and parts.
 *
 * Messages without tags, or whose headers can't be read, keep `NULL`.
 */
internal class MigrationTo94(private val db: SQLiteDatabase) {
    fun addMessageTagsColumn() {
        db.execSQL("ALTER TABLE messages ADD COLUMN tags TEXT")

        val tagsById = mutableListOf<Pair<Long, String>>()
        db.rawQuery(
            "SELECT messages.id, messages.sender_list, messages.subject, message_parts.header, " +
                "EXISTS (SELECT 1 FROM message_parts AS part WHERE part.root = messages.message_part_id " +
                "AND part.mime_type = 'text/calendar') " +
                "FROM messages JOIN message_parts ON (messages.message_part_id = message_parts.id) " +
                "WHERE messages.empty = 0 AND message_parts.header IS NOT NULL",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val tags = tagsOrNull(
                    senderList = cursor.getString(1),
                    subject = cursor.getString(2),
                    headerBytes = cursor.getBlob(3),
                    hasCalendarPart = cursor.getInt(4) == 1,
                )
                if (tags != null) tagsById.add(cursor.getLong(0) to tags)
            }
        }

        db.compileStatement("UPDATE messages SET tags = ? WHERE id = ?").use { statement ->
            for ((messageId, tags) in tagsById) {
                statement.bindString(1, tags)
                statement.bindLong(2, messageId)
                statement.executeUpdateDelete()
            }
        }
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun tagsOrNull(senderList: String?, subject: String?, headerBytes: ByteArray, hasCalendarPart: Boolean) =
        try {
            val header = MimeHeader()
            MessageHeaderParser.parse(headerBytes.inputStream()) { name, value -> header.addRawHeader(name, value) }
            val tags = MessageTagger.tag(header::getHeader, Address.unpack(senderList), subject, hasCalendarPart)
            MessageTagger.encode(tags)
        } catch (e: Exception) {
            null
        }
}
