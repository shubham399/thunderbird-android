package net.thunderbird.feature.mail.message.list.internal.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import net.thunderbird.components.ui.bolt.atom.Surface
import net.thunderbird.components.ui.bolt.atom.text.TextLabelSmall
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.mail.message.list.internal.R
import net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi.Tag

/** Small labels for a message's automatic tags and filter labels. Shows nothing when there are none. */
@Composable
internal fun MessageTags(tags: ImmutableSet<Tag>, labels: ImmutableList<String>, modifier: Modifier = Modifier) {
    if (tags.isEmpty() && labels.isEmpty()) return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BoltTheme.spacings.half),
        verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.half),
    ) {
        for (tag in tags) {
            val (container, content) = tag.colors()
            TagChip(stringResource(tag.label()), container, content)
        }
        for (label in labels) {
            TagChip(label, BoltTheme.colors.secondaryContainer, BoltTheme.colors.onSecondaryContainer)
        }
    }
}

@Composable
private fun TagChip(text: String, container: Color, content: Color) {
    Surface(shape = BoltTheme.shapes.small, color = container, contentColor = content) {
        TextLabelSmall(
            text = text,
            color = content,
            modifier = Modifier.padding(horizontal = BoltTheme.spacings.default, vertical = 2.dp),
        )
    }
}

private fun Tag.label(): Int = when (this) {
    Tag.Important -> R.string.message_tag_important
    Tag.Security -> R.string.message_tag_security
    Tag.Receipt -> R.string.message_tag_receipt
    Tag.Calendar -> R.string.message_tag_calendar
    Tag.Social -> R.string.message_tag_social
    Tag.Notification -> R.string.message_tag_notification
    Tag.Newsletter -> R.string.message_tag_newsletter
}

@Composable
private fun Tag.colors(): Pair<Color, Color> = with(BoltTheme.colors) {
    when (this@colors) {
        Tag.Important -> errorContainer to onErrorContainer
        Tag.Security -> warningContainer to onWarningContainer
        Tag.Receipt -> successContainer to onSuccessContainer
        Tag.Calendar -> primaryContainer to onPrimaryContainer
        Tag.Social -> tertiaryContainer to onTertiaryContainer
        Tag.Notification, Tag.Newsletter -> surfaceContainerHigh to onSurfaceVariant
    }
}
