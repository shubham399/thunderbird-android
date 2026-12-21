package net.thunderbird.feature.mail.message.list.internal.ui.component.organism

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import java.util.Date
import net.thunderbird.components.ui.bolt.atom.button.ButtonFilledTonal
import net.thunderbird.components.ui.bolt.atom.button.ButtonText
import net.thunderbird.components.ui.bolt.atom.card.CardDefaults
import net.thunderbird.components.ui.bolt.atom.card.CardFilled
import net.thunderbird.components.ui.bolt.atom.icon.Icon
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.components.ui.bolt.atom.text.TextBodySmall
import net.thunderbird.components.ui.bolt.atom.text.TextTitleSmall
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.mail.message.list.focus.FOCUS_UNTIL_TURNED_OFF
import net.thunderbird.feature.mail.message.list.internal.R
import net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi

private const val MINUTE_MILLIS = 60_000L
private const val ROTATION_EXPANDED = 180f

/** One entry of the smart inbox list, in display order. */
internal sealed interface SmartInboxEntry {
    val key: Any

    data object FocusBar : SmartInboxEntry {
        override val key = "smart_inbox_focus_bar"
    }

    data class Message(val message: MessageItemUi) : SmartInboxEntry {
        override val key = message.id
    }

    /** A collapsible group: a built-in [category], or the user's [label] when set. */
    data class Section(
        val category: MessageItemUi.Category,
        val total: Int,
        val unread: Int,
        val expanded: Boolean,
        val label: String? = null,
    ) : SmartInboxEntry {
        val id: String = sectionId(category, label)
        override val key = "smart_inbox_section_$id"
    }
}

internal fun sectionId(category: MessageItemUi.Category, label: String?): String =
    if (label != null) "label:$label" else category.name

/**
 * Personal mail first, then one collapsible section per label, then Notifications and Newsletters.
 * A message with a label goes to its first label's section. Focus mode hides the sections.
 */
internal fun buildSmartInboxEntries(
    messages: List<MessageItemUi>,
    isFocusActive: Boolean,
    expandedSections: Set<String>,
): List<SmartInboxEntry> = buildList {
    add(SmartInboxEntry.FocusBar)
    val (labeled, unlabeled) = messages.partition { it.labels.isNotEmpty() }
    val byCategory = unlabeled.groupBy { it.category }
    byCategory[MessageItemUi.Category.Personal].orEmpty().forEach { add(SmartInboxEntry.Message(it)) }
    if (isFocusActive) return@buildList

    val groups = labeled.groupBy { it.labels.first() }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        .map { (label, group) -> Triple(MessageItemUi.Category.Personal, label, group) } +
        listOf(MessageItemUi.Category.Notification, MessageItemUi.Category.Newsletter)
            .map { Triple(it, null, byCategory[it].orEmpty()) }
    for ((category, label, group) in groups) {
        if (group.isEmpty()) continue
        val expanded = sectionId(category, label) in expandedSections
        add(
            SmartInboxEntry.Section(
                category = category,
                total = group.size,
                unread = group.count { it.state != MessageItemUi.State.Read },
                expanded = expanded,
                label = label,
            ),
        )
        if (expanded) group.forEach { add(SmartInboxEntry.Message(it)) }
    }
}

@Composable
internal fun SmartInboxSectionHeader(
    section: SmartInboxEntry.Section,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when {
        section.label != null -> section.label

        section.category == MessageItemUi.Category.Notification ->
            stringResource(R.string.smart_inbox_section_notifications)

        else -> stringResource(R.string.smart_inbox_section_newsletters)
    }
    val rotation by animateFloatAsState(if (section.expanded) ROTATION_EXPANDED else 0f, label = "sectionArrow")

    CardFilled(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = BoltTheme.spacings.double, vertical = BoltTheme.spacings.half),
        onClick = onToggle,
    ) {
        Row(
            modifier = Modifier.padding(BoltTheme.spacings.double),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                TextTitleSmall(text = title)
                TextBodySmall(
                    text = stringResource(R.string.smart_inbox_section_count, section.total, section.unread),
                    color = BoltTheme.colors.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = stringResource(
                    if (section.expanded) {
                        R.string.smart_inbox_section_collapse
                    } else {
                        R.string.smart_inbox_section_expand
                    },
                ),
                modifier = Modifier.rotate(rotation),
            )
        }
    }
}

@Composable
internal fun FocusBar(
    focusUntil: Long,
    isActive: Boolean,
    onStart: (untilEpochMillis: Long) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val background by animateColorAsState(
        targetValue = if (isActive) BoltTheme.colors.primaryContainer else BoltTheme.colors.surfaceContainerLow,
        label = "focusBarBackground",
    )

    CardFilled(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = BoltTheme.spacings.double, vertical = BoltTheme.spacings.default),
        colors = CardDefaults.cardColors(containerColor = background),
    ) {
        Column(modifier = Modifier.padding(BoltTheme.spacings.double)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    TextTitleSmall(text = stringResource(R.string.focus_mode_title))
                    TextBodySmall(
                        text = focusDescription(focusUntil, isActive),
                        color = BoltTheme.colors.onSurfaceVariant,
                    )
                }
                when {
                    isActive -> ButtonText(text = stringResource(R.string.focus_mode_turn_off), onClick = onStop)

                    choosing -> ButtonText(
                        text = stringResource(R.string.focus_mode_cancel),
                        onClick = { choosing = false },
                    )

                    else -> ButtonFilledTonal(
                        text = stringResource(R.string.focus_mode_title),
                        onClick = { choosing = true },
                    )
                }
            }
            AnimatedVisibility(
                visible = choosing && !isActive,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                FocusDurationChoices(
                    onChoose = { until ->
                        choosing = false
                        onStart(until)
                    },
                )
            }
        }
    }
}

@Composable
private fun FocusDurationChoices(onChoose: (untilEpochMillis: Long) -> Unit) {
    val choices = listOf(
        R.string.focus_mode_duration_until_off to null,
        R.string.focus_mode_duration_30_min to 30L,
        R.string.focus_mode_duration_1_hour to 60L,
        R.string.focus_mode_duration_2_hours to 120L,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(BoltTheme.spacings.default)) {
        for ((label, minutes) in choices) {
            ButtonText(
                text = stringResource(label),
                onClick = {
                    val until = minutes?.let { System.currentTimeMillis() + it * MINUTE_MILLIS }
                    onChoose(until ?: FOCUS_UNTIL_TURNED_OFF)
                },
            )
        }
    }
}

@Composable
private fun focusDescription(focusUntil: Long, isActive: Boolean): String = when {
    !isActive -> stringResource(R.string.focus_mode_off_hint)

    focusUntil == FOCUS_UNTIL_TURNED_OFF -> stringResource(R.string.focus_mode_on_until_off)

    else -> stringResource(
        R.string.focus_mode_on_until,
        DateFormat.getTimeFormat(LocalContext.current).format(Date(focusUntil)),
    )
}
