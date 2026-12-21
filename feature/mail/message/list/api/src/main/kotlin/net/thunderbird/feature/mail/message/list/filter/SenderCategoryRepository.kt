package net.thunderbird.feature.mail.message.list.filter

import kotlinx.coroutines.flow.StateFlow
import net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi

/** Smart inbox group the user picked for all mail from a sender, keyed by lowercase email address. */
interface SenderCategoryRepository {
    val rules: StateFlow<Map<String, MessageItemUi.Category>>

    fun set(address: String, category: MessageItemUi.Category)
}
