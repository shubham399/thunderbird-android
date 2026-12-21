package com.fsck.k9.mail

import com.fsck.k9.mail.internet.MimeUtility

/** Automatic tags for a message. Stored comma-separated in `messages.tags`. */
enum class MessageTag {
    IMPORTANT,
    SECURITY,
    RECEIPT,
    CALENDAR,
    SOCIAL,
}

object MessageTagger {
    private val HIGH_X_PRIORITY = Regex("^\\s*[12]\\b")
    private val SECURITY_SUBJECT = Regex(
        "verification code|security code|one[- ]time (code|password|passcode)|\\botp\\b|passcode|" +
            "\\b2fa\\b|two[- ]factor|sign[- ]?in (attempt|alert|code)|new (login|sign[- ]?in)|login alert|" +
            "password reset|reset your password|confirm your (email|account)|security alert",
        RegexOption.IGNORE_CASE,
    )
    private val RECEIPT_SUBJECT = Regex(
        "\\breceipt\\b|\\binvoice\\b|order (confirmation|confirmed|#|number|shipped|placed|received)|" +
            "your order|has shipped|shipping (confirmation|update)|out for delivery|\\bdelivered\\b|" +
            "payment (received|confirmation|successful)|\\brefund\\b",
        RegexOption.IGNORE_CASE,
    )
    private val CALENDAR_SUBJECT = Regex(
        "^(updated )?invitation:|^(accepted|declined|tentative|tentatively accepted):|^canceled event:",
        RegexOption.IGNORE_CASE,
    )
    private val SOCIAL_DOMAINS = listOf(
        "facebookmail.com", "linkedin.com", "twitter.com", "x.com", "instagram.com", "reddit.com",
        "redditmail.com", "pinterest.com", "tiktok.com", "discord.com", "quora.com", "threads.net",
    )

    fun tag(message: Message): Set<MessageTag> = tag(
        getHeader = message::getHeader,
        fromAddresses = message.from,
        subject = message.subject,
        hasCalendarPart = message.hasCalendarPart(),
    )

    fun tag(
        getHeader: (String) -> Array<String>,
        fromAddresses: Array<Address>?,
        subject: String?,
        hasCalendarPart: Boolean,
    ): Set<MessageTag> = buildSet {
        val subjectText = subject.orEmpty()
        if (isHighPriority(getHeader)) add(MessageTag.IMPORTANT)
        if (SECURITY_SUBJECT.containsMatchIn(subjectText)) add(MessageTag.SECURITY)
        if (RECEIPT_SUBJECT.containsMatchIn(subjectText)) add(MessageTag.RECEIPT)
        if (hasCalendarPart || CALENDAR_SUBJECT.containsMatchIn(subjectText.trim())) add(MessageTag.CALENDAR)
        if (fromAddresses.orEmpty().any { it.isFromSocialNetwork() }) add(MessageTag.SOCIAL)
    }

    fun encode(tags: Set<MessageTag>): String? = tags.takeIf { it.isNotEmpty() }?.joinToString(",") { it.name }

    fun decode(value: String?): Set<MessageTag> = value.orEmpty().split(',')
        .mapNotNull { name -> MessageTag.entries.firstOrNull { it.name == name } }
        .toSet()

    private fun isHighPriority(getHeader: (String) -> Array<String>): Boolean =
        getHeader("X-Priority").any { HIGH_X_PRIORITY.containsMatchIn(it) } ||
            getHeader("Importance").any { it.trim().equals("high", ignoreCase = true) } ||
            getHeader("Priority").any { it.trim().equals("urgent", ignoreCase = true) }

    private fun Address.isFromSocialNetwork(): Boolean {
        val domain = address?.substringAfterLast('@')?.lowercase() ?: return false
        return SOCIAL_DOMAINS.any { domain == it || domain.endsWith(".$it") }
    }

    private fun Part.hasCalendarPart(): Boolean =
        MimeUtility.isSameMimeType(mimeType, "text/calendar") ||
            (body as? Multipart)?.bodyParts?.any { it.hasCalendarPart() } == true
}

/** User labels added by filters. Stored in `messages.labels`, split by the ASCII unit separator. */
object MessageLabels {
    private const val SEPARATOR = '\u001F'

    fun encode(labels: Collection<String>): String? =
        labels.map { it.replace(SEPARATOR.toString(), "").trim() }.filter { it.isNotEmpty() }.distinct()
            .takeIf { it.isNotEmpty() }?.joinToString(SEPARATOR.toString())

    fun decode(value: String?): List<String> = value.orEmpty().split(SEPARATOR).filter { it.isNotEmpty() }
}
