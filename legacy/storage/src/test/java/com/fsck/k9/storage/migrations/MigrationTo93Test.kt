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
class MigrationTo93Test {
    private val database = SQLiteDatabase.create(null).apply {
        execSQL(
            "CREATE TABLE messages " +
                "(id INTEGER PRIMARY KEY, empty INTEGER default 0, sender_list TEXT, message_part_id INTEGER)",
        )
        execSQL("CREATE TABLE message_parts (id INTEGER PRIMARY KEY, header TEXT)")
    }
    private val testSubject = MigrationTo93(database)

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `should add category column and fill it from stored headers`() {
        // Arrange
        insertMessage(id = 1, from = "alice@example.com", header = "Subject: Hi\r\n\r\n")
        insertMessage(id = 2, from = "news@example.com", header = "List-Id: <list.example.com>\r\n\r\n")
        insertMessage(id = 3, from = "noreply@example.com", header = "Subject: Alert\r\n\r\n")
        insertMessage(id = 4, from = "bob@example.com", header = null)

        // Act
        testSubject.addMessageCategoryColumn()

        // Assert
        assertThat(readCategories()).containsOnly(
            1L to "PERSONAL",
            2L to "NEWSLETTER",
            3L to "NOTIFICATION",
            4L to null,
        )
    }

    private fun insertMessage(id: Long, from: String, header: String?) {
        database.execSQL(
            "INSERT INTO message_parts (id, header) VALUES (?, ?)",
            arrayOf<Any?>(id, header?.toByteArray()),
        )
        database.execSQL(
            "INSERT INTO messages (id, sender_list, message_part_id) VALUES (?, ?, ?)",
            arrayOf<Any>(id, Address.pack(arrayOf(Address(from))), id),
        )
    }

    private fun readCategories(): List<Pair<Long, String?>> {
        return database.rawQuery("SELECT id, category FROM messages", null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.getLong(0) to if (cursor.isNull(1)) null else cursor.getString(1))
                }
            }
        }
    }
}
