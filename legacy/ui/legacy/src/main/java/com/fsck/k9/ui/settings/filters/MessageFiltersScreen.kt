package com.fsck.k9.ui.settings.filters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.fsck.k9.ui.R
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import net.thunderbird.components.ui.bolt.atom.button.ButtonFilled
import net.thunderbird.components.ui.bolt.atom.button.ButtonIcon
import net.thunderbird.components.ui.bolt.atom.button.ButtonOutlined
import net.thunderbird.components.ui.bolt.atom.button.ButtonSegmentedSingleChoice
import net.thunderbird.components.ui.bolt.atom.card.CardOutlined
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.atom.text.TextTitleMedium
import net.thunderbird.components.ui.bolt.atom.textfield.TextFieldOutlined
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.mail.message.list.filter.MessageFilter
import net.thunderbird.feature.mail.message.list.filter.MessageFilter.Action
import net.thunderbird.feature.mail.message.list.filter.MessageFilter.Field

@Composable
internal fun MessageFiltersScreen(
    filters: ImmutableList<MessageFilter>,
    runResult: String?,
    isRunning: Boolean,
    onAdd: (MessageFilter) -> Unit,
    onRemove: (MessageFilter) -> Unit,
    onRunNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(BoltTheme.spacings.double),
        verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.double),
    ) {
        item { TextBodyMedium(text = stringResource(R.string.message_filters_description)) }
        items(filters, key = { it.id }) { filter ->
            FilterRow(filter = filter, onRemove = { onRemove(filter) }, modifier = Modifier.animateItem())
        }
        item { NewFilterForm(onAdd = onAdd) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.default)) {
                ButtonOutlined(
                    text = stringResource(R.string.message_filters_run_now),
                    onClick = onRunNow,
                    enabled = filters.isNotEmpty() && !isRunning,
                )
                runResult?.let { TextBodyMedium(text = it) }
            }
        }
    }
}

@Composable
private fun FilterRow(filter: MessageFilter, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    CardOutlined(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = BoltTheme.spacings.double),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(vertical = BoltTheme.spacings.oneHalf)) {
                TextBodyMedium(text = conditionText(filter))
                TextBodyMedium(text = actionText(filter), color = BoltTheme.colors.onSurfaceVariant)
            }
            ButtonIcon(
                onClick = onRemove,
                imageVector = Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.message_filters_remove),
            )
        }
    }
}

@Composable
private fun NewFilterForm(onAdd: (MessageFilter) -> Unit) {
    var field by rememberSaveable { mutableStateOf(Field.Sender) }
    var text by rememberSaveable { mutableStateOf("") }
    var action by rememberSaveable { mutableStateOf(Action.AddLabel) }
    var label by rememberSaveable { mutableStateOf("") }
    val fieldNames = Field.entries.associateWith { fieldName(it) }
    val actionNames = Action.entries.associateWith { actionName(it) }
    val canAdd = text.isNotBlank() && (action != Action.AddLabel || label.isNotBlank())

    Column(verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.default)) {
        TextTitleMedium(text = stringResource(R.string.message_filters_new))
        TextBodyMedium(text = stringResource(R.string.message_filters_when))
        ButtonSegmentedSingleChoice(
            onClick = { field = it },
            options = Field.entries.toImmutableList(),
            optionTitle = { fieldNames.getValue(it) },
            selectedOption = field,
        )
        TextFieldOutlined(
            value = text,
            onValueChange = { text = it },
            label = stringResource(
                if (field == Field.Tag) R.string.message_filters_tag_hint else R.string.message_filters_contains_hint,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        TextBodyMedium(text = stringResource(R.string.message_filters_then))
        ButtonSegmentedSingleChoice(
            onClick = { action = it },
            options = Action.entries.toImmutableList(),
            optionTitle = { actionNames.getValue(it) },
            selectedOption = action,
        )
        if (action == Action.AddLabel) {
            TextFieldOutlined(
                value = label,
                onValueChange = { label = it },
                label = stringResource(R.string.message_filters_label_hint),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ButtonFilled(
            text = stringResource(R.string.message_filters_add),
            enabled = canAdd,
            onClick = {
                onAdd(
                    MessageFilter(
                        id = UUID.randomUUID().toString(),
                        field = field,
                        text = text.trim(),
                        action = action,
                        label = if (action == Action.AddLabel) label.trim() else "",
                    ),
                )
                text = ""
                label = ""
            },
        )
    }
}

@Composable
private fun fieldName(field: Field): String = stringResource(
    when (field) {
        Field.Sender -> R.string.message_filters_field_sender
        Field.Recipient -> R.string.message_filters_field_recipient
        Field.Subject -> R.string.message_filters_field_subject
        Field.Tag -> R.string.message_filters_field_tag
    },
)

@Composable
private fun actionName(action: Action): String = stringResource(
    when (action) {
        Action.MoveToTrash -> R.string.message_filters_action_trash
        Action.AddLabel -> R.string.message_filters_action_label
    },
)

@Composable
private fun conditionText(filter: MessageFilter): String = if (filter.field == Field.Tag) {
    stringResource(R.string.message_filters_condition_tag, filter.text)
} else {
    stringResource(R.string.message_filters_condition_contains, fieldName(filter.field), filter.text)
}

@Composable
private fun actionText(filter: MessageFilter): String = when (filter.action) {
    Action.MoveToTrash -> stringResource(R.string.message_filters_action_trash)
    Action.AddLabel -> stringResource(R.string.message_filters_action_label_named, filter.label)
}
