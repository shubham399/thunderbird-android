package com.fsck.k9.storage.migrations

import android.database.sqlite.SQLiteDatabase
import assertk.assertThat
import assertk.assertions.containsOnly
import com.fsck.k9.mail.Address
import kotlin.test.Test
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTo94Test {
    private val database = SQLiteDatabase.create(null).apply {
        execSQL(
            "CREATE TABLE messages (id INTEGER PRIMARY KEY, empty INTEGER default 0, subject TEXT, " +
                "sender_list TEXT, message_part_id INTEGER)",
        )
        execSQL("CREATE TABLE message_parts (id INTEGER PRIMARY KEY, root INTEGER, mime_type TEXT, header TEXT)")
    }
    private val testSubject = MigrationTo94(database)

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `should add tags column and fill it from stored headers, subject and parts`() {
        // Arrange
        insertMessage(id = 1, subject = "Lunch?", header = "Subject: Lunch?\r\n\r\n")
        insertMessage(id = 2, subject = "Your receipt", header = "X-Priority: 1\r\n\r\n")
        insertMessage(id = 3, subject = "Team sync", header = "Subject: Team sync\r\n\r\n")
        database.execSQL("INSERT INTO message_parts (id, root, mime_type) VALUES (30, 3, 'text/calendar')")
        insertMessage(id = 4, subject = "Your receipt", header = null)

        // Act
        testSubject.addMessageTagsColumn()

        // Assert
        assertThat(readTags()).containsOnly(
            1L to null,
            2L to "IMPORTANT,RECEIPT",
            3L to "CALENDAR",
            4L to null,
        )
    }

    private fun insertMessage(id: Long, subject: String, header: String?) {
        database.execSQL(
            "INSERT INTO message_parts (id, root, header) VALUES (?, ?, ?)",
            arrayOf<Any?>(id, id, header?.toByteArray()),
        )
        database.execSQL(
            "INSERT INTO messages (id, subject, sender_list, message_part_id) VALUES (?, ?, ?, ?)",
            arrayOf<Any>(id, subject, Address.pack(arrayOf(Address("alice@example.com"))), id),
        )
    }

    private fun readTags(): List<Pair<Long, String?>> {
        return database.rawQuery("SELECT id, tags FROM messages", null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.getLong(0) to if (cursor.isNull(1)) null else cursor.getString(1))
                }
            }
        }
    }
}
