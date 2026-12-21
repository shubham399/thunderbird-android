package com.fsck.k9.mail

import assertk.assertThat
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.Test

class MessageTaggerTest {
    private val testSubject = MessageTagger

    @Test
    fun `high priority headers should be important`() {
        assertThat(tag(headers = mapOf("X-Priority" to "1 (Highest)"))).containsOnly(MessageTag.IMPORTANT)
        assertThat(tag(headers = mapOf("Importance" to "High"))).containsOnly(MessageTag.IMPORTANT)
        assertThat(tag(headers = mapOf("Priority" to "urgent"))).containsOnly(MessageTag.IMPORTANT)
    }

    @Test
    fun `normal priority should not be important`() {
        assertThat(tag(headers = mapOf("X-Priority" to "3 (Normal)"))).isEmpty()
    }

    @Test
    fun `code and sign-in subjects should be security`() {
        assertThat(tag(subject = "Your verification code is 123456")).containsOnly(MessageTag.SECURITY)
        assertThat(tag(subject = "New sign-in to your account")).containsOnly(MessageTag.SECURITY)
        assertThat(tag(subject = "Password reset request")).containsOnly(MessageTag.SECURITY)
    }

    @Test
    fun `order and receipt subjects should be receipts`() {
        assertThat(tag(subject = "Your receipt from Example")).containsOnly(MessageTag.RECEIPT)
        assertThat(tag(subject = "Your order has shipped")).containsOnly(MessageTag.RECEIPT)
        assertThat(tag(subject = "Invoice #42")).containsOnly(MessageTag.RECEIPT)
    }

    @Test
    fun `calendar part or invite subject should be calendar`() {
        assertThat(tag(hasCalendarPart = true)).containsOnly(MessageTag.CALENDAR)
        assertThat(tag(subject = "Invitation: Team sync @ Mon")).containsOnly(MessageTag.CALENDAR)
    }

    @Test
    fun `social network sender should be social`() {
        assertThat(tag(from = "notification@facebookmail.com")).containsOnly(MessageTag.SOCIAL)
        assertThat(tag(from = "messages-noreply@linkedin.com")).containsOnly(MessageTag.SOCIAL)
        assertThat(tag(from = "someone@notlinkedin.com")).isEmpty()
    }

    @Test
    fun `plain personal mail should have no tags`() {
        assertThat(tag(subject = "Lunch tomorrow?", from = "alice@example.com")).isEmpty()
    }

    @Test
    fun `encode and decode should round trip and ignore unknown names`() {
        val tags = setOf(MessageTag.IMPORTANT, MessageTag.RECEIPT)

        assertThat(testSubject.decode(testSubject.encode(tags))).isEqualTo(tags)
        assertThat(testSubject.encode(emptySet())).isNull()
        assertThat(testSubject.decode("RECEIPT,UNKNOWN")).containsOnly(MessageTag.RECEIPT)
        assertThat(testSubject.decode(null)).isEmpty()
    }

    private fun tag(
        headers: Map<String, String> = emptyMap(),
        subject: String? = null,
        from: String = "alice@example.com",
        hasCalendarPart: Boolean = false,
    ): Set<MessageTag> = testSubject.tag(
        getHeader = { name -> headers.filterKeys { it.equals(name, ignoreCase = true) }.values.toTypedArray() },
        fromAddresses = arrayOf(Address(from)),
        subject = subject,
        hasCalendarPart = hasCalendarPart,
    )
}
