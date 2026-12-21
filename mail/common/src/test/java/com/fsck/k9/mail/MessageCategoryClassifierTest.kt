package com.fsck.k9.mail

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.Test

class MessageCategoryClassifierTest {
    private val testSubject = MessageCategoryClassifier

    @Test
    fun `List-Unsubscribe header should be a newsletter`() {
        assertThat(classify(headers = mapOf("List-Unsubscribe" to "<mailto:unsub@example.com>")))
            .isEqualTo(MessageCategory.NEWSLETTER)
    }

    @Test
    fun `List-Id header should be a newsletter`() {
        assertThat(classify(headers = mapOf("List-Id" to "<list.example.com>")))
            .isEqualTo(MessageCategory.NEWSLETTER)
    }

    @Test
    fun `Precedence bulk or list should be a newsletter`() {
        assertThat(classify(headers = mapOf("Precedence" to " Bulk"))).isEqualTo(MessageCategory.NEWSLETTER)
        assertThat(classify(headers = mapOf("Precedence" to "list"))).isEqualTo(MessageCategory.NEWSLETTER)
    }

    @Test
    fun `newsletter rule should win over notification rule`() {
        val result = classify(headers = mapOf("List-Id" to "<list.example.com>"), from = "noreply@example.com")

        assertThat(result).isEqualTo(MessageCategory.NEWSLETTER)
    }

    @Test
    fun `Auto-Submitted other than no should be a notification`() {
        assertThat(classify(headers = mapOf("Auto-Submitted" to "auto-generated")))
            .isEqualTo(MessageCategory.NOTIFICATION)
    }

    @Test
    fun `Auto-Submitted no should be personal`() {
        assertThat(classify(headers = mapOf("Auto-Submitted" to " No"))).isEqualTo(MessageCategory.PERSONAL)
    }

    @Test
    fun `Precedence junk should be a notification`() {
        assertThat(classify(headers = mapOf("Precedence" to "junk"))).isEqualTo(MessageCategory.NOTIFICATION)
    }

    @Test
    fun `automated sender local parts should be a notification`() {
        val senders = listOf(
            "noreply@example.com",
            "No-Reply@example.com",
            "donotreply@example.com",
            "do-not-reply@example.com",
            "notification@example.com",
            "notifications+abc@example.com",
            "notify@example.com",
            "ALERTS@example.com",
            "mailer-daemon@example.com",
            "postmaster@example.com",
        )

        for (sender in senders) {
            assertThat(classify(from = sender), sender).isEqualTo(MessageCategory.NOTIFICATION)
        }
    }

    @Test
    fun `sender that only contains an automated word should be personal`() {
        assertThat(classify(from = "alertsmith@example.com")).isEqualTo(MessageCategory.PERSONAL)
    }

    @Test
    fun `plain message should be personal`() {
        assertThat(classify(from = "alice@example.com")).isEqualTo(MessageCategory.PERSONAL)
    }

    @Test
    fun `missing sender should be personal`() {
        assertThat(testSubject.classify({ emptyArray() }, null)).isEqualTo(MessageCategory.PERSONAL)
    }

    private fun classify(headers: Map<String, String> = emptyMap(), from: String? = null): MessageCategory {
        val getHeader = { name: String ->
            headers.filterKeys { it.equals(name, ignoreCase = true) }.values.toTypedArray()
        }
        val fromAddresses = from?.let { arrayOf(Address(it)) }
        return testSubject.classify(getHeader, fromAddresses)
    }
}
