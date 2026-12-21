package com.fsck.k9.storage.migrations

import android.database.sqlite.SQLiteDatabase
import com.fsck.k9.mail.Address
import com.fsck.k9.mail.MessageCategoryClassifier
import com.fsck.k9.mail.internet.MimeHeader
import com.fsck.k9.mail.message.MessageHeaderParser

/**
 * Adds the `category` column to the `messages` table and fills it from the stored headers of each message.
 *
 * Messages whose headers can't be read keep `NULL`, which is read as "personal".
 */
internal class MigrationTo93(private val db: SQLiteDatabase) {
    fun addMessageCategoryColumn() {
        db.execSQL("ALTER TABLE messages ADD COLUMN category TEXT")

        val categories = mutableListOf<Pair<Long, String>>()
        db.rawQuery(
            "SELECT messages.id, messages.sender_list, message_parts.header FROM messages " +
                "JOIN message_parts ON (messages.message_part_id = message_parts.id) " +
                "WHERE messages.empty = 0 AND message_parts.header IS NOT NULL",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val category = classifyOrNull(senderList = cursor.getString(1), headerBytes = cursor.getBlob(2))
                if (category != null) categories.add(cursor.getLong(0) to category)
            }
        }

        db.compileStatement("UPDATE messages SET category = ? WHERE id = ?").use { statement ->
            for ((messageId, category) in categories) {
                statement.bindString(1, category)
                statement.bindLong(2, messageId)
                statement.executeUpdateDelete()
            }
        }
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun classifyOrNull(senderList: String?, headerBytes: ByteArray): String? {
        return try {
            val header = MimeHeader()
            MessageHeaderParser.parse(headerBytes.inputStream()) { name, value -> header.addRawHeader(name, value) }
            MessageCategoryClassifier.classify(header::getHeader, Address.unpack(senderList)).name
        } catch (e: Exception) {
            null
        }
    }
}
