package com.fsck.k9.ui.settings.tags

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fsck.k9.mail.MessageTag
import com.fsck.k9.ui.R
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import net.thunderbird.components.ui.bolt.atom.Switch
import net.thunderbird.components.ui.bolt.atom.button.ButtonFilled
import net.thunderbird.components.ui.bolt.atom.button.ButtonIcon
import net.thunderbird.components.ui.bolt.atom.card.CardOutlined
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLarge
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.atom.text.TextTitleMedium
import net.thunderbird.components.ui.bolt.atom.textfield.TextFieldOutlined
import net.thunderbird.components.ui.bolt.theme.BoltTheme

@Suppress("LongParameterList")
@Composable
internal fun MessageTagsScreen(
    customTags: ImmutableList<String>,
    hiddenDefaultTags: ImmutableSet<String>,
    onDefaultTagChange: (name: String, enabled: Boolean) -> Unit,
    onAdd: (String) -> Unit,
    onRename: (oldName: String, newName: String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(BoltTheme.spacings.double),
        verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.default),
    ) {
        item { TextTitleMedium(text = stringResource(R.string.message_tags_default_title)) }
        item { TextBodyMedium(text = stringResource(R.string.message_tags_default_description)) }
        items(MessageTag.entries, key = { "default_${it.name}" }) { tag ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextBodyLarge(text = stringResource(tag.labelRes()), modifier = Modifier.weight(1f))
                Switch(
                    checked = tag.name !in hiddenDefaultTags,
                    onCheckedChange = { onDefaultTagChange(tag.name, it) },
                )
            }
        }
        item {
            TextTitleMedium(
                text = stringResource(R.string.message_tags_custom_title),
                modifier = Modifier.padding(top = BoltTheme.spacings.double),
            )
        }
        item { TextBodyMedium(text = stringResource(R.string.message_tags_custom_description)) }
        items(customTags, key = { "custom_$it" }) { name ->
            CustomTagRow(
                name = name,
                onRename = { onRename(name, it) },
                onRemove = { onRemove(name) },
                modifier = Modifier.animateItem(),
            )
        }
        item { NewTagForm(onAdd = onAdd) }
    }
}

@Composable
private fun CustomTagRow(
    name: String,
    onRename: (String) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by rememberSaveable(name) { mutableStateOf(false) }
    var text by rememberSaveable(name) { mutableStateOf(name) }
    CardOutlined(modifier = modifier.fillMaxWidth(), onClick = { editing = true }) {
        Row(
            modifier = Modifier.padding(start = BoltTheme.spacings.double),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (editing) {
                TextFieldOutlined(
                    value = text,
                    onValueChange = { text = it },
                    label = stringResource(R.string.message_tags_name_hint),
                    modifier = Modifier.weight(1f).padding(vertical = BoltTheme.spacings.default),
                )
                ButtonIcon(
                    onClick = {
                        editing = false
                        if (text.isNotBlank() && text.trim() != name) onRename(text) else text = name
                    },
                    imageVector = Icons.Outlined.Check,
                    contentDescription = stringResource(R.string.message_tags_rename),
                )
            } else {
                TextBodyLarge(
                    text = name,
                    modifier = Modifier.weight(1f).padding(vertical = BoltTheme.spacings.oneHalf),
                )
                ButtonIcon(
                    onClick = onRemove,
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.message_tags_remove),
                )
            }
        }
    }
}

@Composable
private fun NewTagForm(onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextFieldOutlined(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.message_tags_name_hint),
            modifier = Modifier.weight(1f).padding(end = BoltTheme.spacings.default),
        )
        ButtonFilled(
            text = stringResource(R.string.message_tags_add),
            enabled = name.isNotBlank(),
            onClick = {
                onAdd(name)
                name = ""
            },
        )
    }
}

private fun MessageTag.labelRes(): Int = when (this) {
    MessageTag.IMPORTANT -> R.string.message_override_tag_important
    MessageTag.SECURITY -> R.string.message_override_tag_security
    MessageTag.RECEIPT -> R.string.message_override_tag_receipt
    MessageTag.CALENDAR -> R.string.message_override_tag_calendar
    MessageTag.SOCIAL -> R.string.message_override_tag_social
}
