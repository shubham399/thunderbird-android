package com.fsck.k9.mail

/**
 * Smart inbox group of a message. Stored in `messages.category`; a missing value means [PERSONAL].
 */
enum class MessageCategory {
    PERSONAL,
    NOTIFICATION,
    NEWSLETTER,
}

object MessageCategoryClassifier {
    private val AUTOMATED_LOCAL_PART = Regex(
        "^(noreply|no-reply|donotreply|do-not-reply|notifications?|notify|alerts|mailer-daemon|postmaster)([._+-].*)?$",
        RegexOption.IGNORE_CASE,
    )

    /**
     * First match wins: list headers make a newsletter, auto-submitted mail or an automated sender makes a
     * notification, everything else is personal.
     */
    fun classify(getHeader: (String) -> Array<String>, fromAddresses: Array<Address>?): MessageCategory {
        val precedence = getHeader("Precedence").map { it.trim().lowercase() }

        return when {
            getHeader("List-Unsubscribe").isNotEmpty() ||
                getHeader("List-Id").isNotEmpty() ||
                precedence.any { it == "bulk" || it == "list" } -> MessageCategory.NEWSLETTER

            getHeader("Auto-Submitted").any { !it.trim().equals("no", ignoreCase = true) } ||
                "junk" in precedence ||
                fromAddresses.orEmpty().any { it.isAutomatedSender() } -> MessageCategory.NOTIFICATION

            else -> MessageCategory.PERSONAL
        }
    }

    private fun Address.isAutomatedSender(): Boolean {
        val localPart = address?.substringBefore('@') ?: return false
        return AUTOMATED_LOCAL_PART.matches(localPart)
    }
}
