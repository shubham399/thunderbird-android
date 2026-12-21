package net.thunderbird.feature.mail.message.list.filter

import kotlinx.coroutines.flow.StateFlow

/**
 * The user's tags. Default tags (Important, Security, Receipt, Calendar, Social) are added automatically and can be
 * switched off. Custom tags are the user's own; on a message they are stored as labels.
 */
interface MessageTagRepository {
    /** Custom tag names, in the order the user added them. */
    val customTags: StateFlow<List<String>>

    /** Names of default tags the user switched off, like `RECEIPT`. */
    val hiddenDefaultTags: StateFlow<Set<String>>

    /** Adds [name] unless a tag with that name, ignoring case, already exists. */
    fun addCustomTag(name: String)

    fun removeCustomTag(name: String)

    fun renameCustomTag(oldName: String, newName: String)

    fun setDefaultTagHidden(name: String, hidden: Boolean)
}
