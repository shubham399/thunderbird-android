package net.thunderbird.feature.mail.message.list.internal.filter

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import net.thunderbird.feature.mail.message.list.filter.MessageFilter
import net.thunderbird.feature.mail.message.list.filter.MessageFilter.Action
import net.thunderbird.feature.mail.message.list.filter.MessageFilter.Field

class MessageFilterTest {
    @Test
    fun `sender, recipient and subject should match text ignoring case`() {
        assertThat(filter(Field.Sender, "@Shop.example").matchesSample()).isTrue()
        assertThat(filter(Field.Recipient, "team@").matchesSample()).isTrue()
        assertThat(filter(Field.Subject, "ORDER").matchesSample()).isTrue()
        assertThat(filter(Field.Subject, "invoice").matchesSample()).isFalse()
    }

    @Test
    fun `tag should match a whole tag name`() {
        assertThat(filter(Field.Tag, "newsletter").matchesSample()).isTrue()
        assertThat(filter(Field.Tag, "news").matchesSample()).isFalse()
    }

    @Test
    fun `blank text should never match`() {
        assertThat(filter(Field.Sender, "  ").matchesSample()).isFalse()
    }

    @Test
    fun `codec should round trip filters and drop broken entries`() {
        val testSubject = MessageFilterCodec
        val filters = listOf(
            filter(Field.Sender, "a@b.example"),
            MessageFilter("2", Field.Tag, "NEWSLETTER", Action.AddLabel, "Reading"),
        )

        assertThat(testSubject.decode(testSubject.encode(filters))).isEqualTo(filters)
        assertThat(testSubject.decode(null)).isEqualTo(emptyList())
        assertThat(testSubject.decode("broken")).isEqualTo(emptyList())
    }

    private fun filter(field: Field, text: String) = MessageFilter("1", field, text, Action.MoveToTrash)

    private fun MessageFilter.matchesSample() = matches(
        senders = listOf("deals@shop.example", "Shop"),
        recipients = listOf("team@example.com"),
        subject = "Your order",
        tags = setOf("NEWSLETTER", "RECEIPT"),
    )
}

class SenderCategoryCodecTest {
    @Test
    fun `sender rules should round trip and drop broken entries`() {
        val rules = mapOf(
            "news@shop.example" to net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi.Category.Newsletter,
        )

        assertThat(
            DefaultSenderCategoryRepository.decode(DefaultSenderCategoryRepository.encode(rules)),
        ).isEqualTo(rules)
        assertThat(DefaultSenderCategoryRepository.decode("broken")).isEqualTo(emptyMap())
    }
}

class MessageTagCodecTest {
    @Test
    fun `tag names should round trip and lose separator characters`() {
        val testSubject = DefaultMessageTagRepository

        assertThat(testSubject.decode(testSubject.encode(listOf("Work", "Bills")))).isEqualTo(listOf("Work", "Bills"))
        assertThat(testSubject.clean(" Wo\u001Frk ")).isEqualTo("Work")
        assertThat(testSubject.decode(null)).isEqualTo(emptyList())
    }
}
