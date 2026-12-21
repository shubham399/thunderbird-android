package net.thunderbird.feature.mail.message.list.internal.ui.component.organism

import androidx.compose.ui.graphics.Color
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.message.list.ui.state.Account
import net.thunderbird.feature.mail.message.list.ui.state.ComposedAddressUi
import net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi
import net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi.Category

class SmartInboxEntriesTest {
    private val personal = message("p1", Category.Personal)
    private val notification = message("n1", Category.Notification, MessageItemUi.State.Read)
    private val newsletter = message("l1", Category.Newsletter)
    private val messages = listOf(newsletter, personal, notification)

    @Test
    fun `should list personal mail first and collapse the other groups`() {
        // Act
        val result = buildSmartInboxEntries(messages, isFocusActive = false, expandedSections = emptySet())

        // Assert
        assertThat(result).containsExactly(
            SmartInboxEntry.FocusBar,
            SmartInboxEntry.Message(personal),
            SmartInboxEntry.Section(Category.Notification, total = 1, unread = 0, expanded = false),
            SmartInboxEntry.Section(Category.Newsletter, total = 1, unread = 1, expanded = false),
        )
    }

    @Test
    fun `should show messages of an expanded group under its header`() {
        // Act
        val result = buildSmartInboxEntries(
            messages,
            isFocusActive = false,
            expandedSections = setOf(Category.Newsletter.name),
        )

        // Assert
        assertThat(result).containsExactly(
            SmartInboxEntry.FocusBar,
            SmartInboxEntry.Message(personal),
            SmartInboxEntry.Section(Category.Notification, total = 1, unread = 0, expanded = false),
            SmartInboxEntry.Section(Category.Newsletter, total = 1, unread = 1, expanded = true),
            SmartInboxEntry.Message(newsletter),
        )
    }

    @Test
    fun `focus mode should hide every group except personal`() {
        // Act
        val result = buildSmartInboxEntries(
            messages,
            isFocusActive = true,
            expandedSections = setOf(Category.Newsletter.name),
        )

        // Assert
        assertThat(result).containsExactly(SmartInboxEntry.FocusBar, SmartInboxEntry.Message(personal))
    }

    @Test
    fun `labeled mail should get its own section before the built-in groups`() {
        // Arrange
        val work = message("w1", Category.Personal).copy(labels = persistentListOf("Work"))

        // Act
        val result = buildSmartInboxEntries(
            listOf(personal, work, newsletter),
            isFocusActive = false,
            expandedSections = setOf("label:Work"),
        )

        // Assert
        assertThat(result).containsExactly(
            SmartInboxEntry.FocusBar,
            SmartInboxEntry.Message(personal),
            SmartInboxEntry.Section(Category.Personal, total = 1, unread = 1, expanded = true, label = "Work"),
            SmartInboxEntry.Message(work),
            SmartInboxEntry.Section(Category.Newsletter, total = 1, unread = 1, expanded = false),
        )
    }

    private fun message(
        id: String,
        category: Category,
        state: MessageItemUi.State = MessageItemUi.State.Unread,
    ) = MessageItemUi(
        state = state,
        id = id,
        messageReference = id,
        account = Account(id = AccountIdFactory.create(), color = Color.Unspecified),
        senders = ComposedAddressUi(displayName = "sender"),
        subject = "subject",
        excerpt = "excerpt",
        formattedReceivedAt = "Jan 2026",
        hasAttachments = false,
        starred = false,
        encrypted = false,
        answered = false,
        forwarded = false,
        selected = false,
        category = category,
    )
}
