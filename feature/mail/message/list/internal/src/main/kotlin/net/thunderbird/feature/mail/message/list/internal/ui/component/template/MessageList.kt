package net.thunderbird.feature.mail.message.list.internal.ui.component.template

import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.core.common.action.SwipeActions
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.message.list.focus.FOCUS_UNTIL_TURNED_OFF
import net.thunderbird.feature.mail.message.list.focus.FocusModeManager
import net.thunderbird.feature.mail.message.list.internal.ui.MessageListScreenAccessibilityState
import net.thunderbird.feature.mail.message.list.internal.ui.component.MessageListItem
import net.thunderbird.feature.mail.message.list.internal.ui.component.MessageTags
import net.thunderbird.feature.mail.message.list.internal.ui.component.organism.FocusBar
import net.thunderbird.feature.mail.message.list.internal.ui.component.organism.MessageListFooter
import net.thunderbird.feature.mail.message.list.internal.ui.component.organism.MessageListSwipeableItem
import net.thunderbird.feature.mail.message.list.internal.ui.component.organism.SmartInboxEntry
import net.thunderbird.feature.mail.message.list.internal.ui.component.organism.SmartInboxSectionHeader
import net.thunderbird.feature.mail.message.list.internal.ui.component.organism.buildSmartInboxEntries
import net.thunderbird.feature.mail.message.list.preferences.MessageListPreferences
import net.thunderbird.feature.mail.message.list.ui.component.MessageListScope
import net.thunderbird.feature.mail.message.list.ui.component.ScrollEvent
import net.thunderbird.feature.mail.message.list.ui.event.MessageItemEvent
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.MessageItemUi
import net.thunderbird.feature.mail.message.list.ui.state.MessageListState
import net.thunderbird.feature.mail.message.list.ui.state.PaginationUi
import org.koin.compose.koinInject

const val TEST_TAG_MESSAGE_LIST_ROOT = "TestMessageList_Root"

@Composable
internal fun MessageListScope.MessageList(
    state: MessageListState,
    dispatchEvent: (MessageListEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val preferences = state.preferences
    val isSmartInbox = state.isSmartInbox()

    // Only resolved with the smart inbox on, so previews and tests without it need no FocusModeManager.
    val focusModeManager = if (isSmartInbox) koinInject<FocusModeManager>() else null
    val focusUntil = focusModeManager?.focusUntil?.collectAsState()?.value ?: 0L
    val isFocusActive = isSmartInbox && rememberIsFocusActive(focusUntil)
    var expandedCategories by rememberSaveable(state.metadata.folder?.id) {
        mutableStateOf(emptySet<MessageItemUi.Category>())
    }

    val entries = remember(state.messages, isSmartInbox, isFocusActive, expandedCategories) {
        listEntries(state.messages, isSmartInbox, isFocusActive, expandedCategories)
    }

    val listState = rememberMessageListLazyState(state, dispatchEvent)

    val showAccountIndicator = state.metadata.showAccountIndicator
    val swipeActions = state.metadata.swipeActions

    ScrollEventEffect(state.messages, entries, listState)

    LazyColumn(
        modifier = modifier.testTag(TEST_TAG_MESSAGE_LIST_ROOT),
        state = listState,
        contentPadding = PaddingValues(bottom = BoltTheme.sizes.large),
    ) {
        items(
            items = entries,
            key = { entry -> entry.key },
            contentType = { entry -> if (entry is SmartInboxEntry.Message) entry.message.state else entry::class },
        ) { entry ->
            when (entry) {
                SmartInboxEntry.FocusBar -> FocusBar(
                    focusUntil = focusUntil,
                    isActive = isFocusActive,
                    onStart = { until -> focusModeManager?.start(until) },
                    onStop = { focusModeManager?.stop() },
                    modifier = Modifier.animateItem(),
                )

                is SmartInboxEntry.Section -> SmartInboxSectionHeader(
                    section = entry,
                    onToggle = { expandedCategories = expandedCategories.toggle(entry.category) },
                    modifier = Modifier.animateItem(),
                )

                is SmartInboxEntry.Message -> if (preferences != null) {
                    MessageRow(
                        message = entry.message,
                        swipeActions = swipeActions[entry.message.account.id],
                        showAccountIndicator = showAccountIndicator,
                        preferences = preferences,
                        dispatchEvent = dispatchEvent,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        if (state.metadata.footer.text.isNotBlank()) {
            item {
                MessageListFooter(state, dispatchEvent, Modifier.animateItem(placementSpec = snap()))
            }
        }
    }
}

private fun listEntries(
    messages: List<MessageItemUi>,
    isSmartInbox: Boolean,
    isFocusActive: Boolean,
    expandedCategories: Set<MessageItemUi.Category>,
): ImmutableList<SmartInboxEntry> = if (isSmartInbox) {
    buildSmartInboxEntries(messages, isFocusActive, expandedCategories)
} else {
    messages.map { SmartInboxEntry.Message(it) }
}.toImmutableList()

private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

private fun MessageListState.isSmartInbox(): Boolean =
    preferences?.smartInbox == true &&
        this !is MessageListState.SearchingMessages &&
        metadata.folder.let { folder -> folder == null || folder.type == FolderType.INBOX }

@Suppress("LongParameterList")
@Composable
private fun MessageRow(
    message: MessageItemUi,
    swipeActions: SwipeActions?,
    showAccountIndicator: Boolean,
    preferences: MessageListPreferences,
    dispatchEvent: (MessageListEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val avatarWidth =
        if (preferences.showMessageAvatar) BoltTheme.sizes.iconAvatar + BoltTheme.spacings.double else 0.dp
    MessageListSwipeableItem(message, swipeActions, dispatchEvent, modifier) { accessibilityState ->
        Column {
            MessageRowContent(message, showAccountIndicator, preferences, accessibilityState, dispatchEvent)
            MessageTags(
                tags = message.tags,
                labels = message.labels,
                modifier = Modifier.padding(
                    start = BoltTheme.spacings.double + avatarWidth,
                    end = BoltTheme.spacings.double,
                    bottom = BoltTheme.spacings.default,
                ),
            )
        }
    }
}

@Composable
private fun MessageRowContent(
    message: MessageItemUi,
    showAccountIndicator: Boolean,
    preferences: MessageListPreferences,
    accessibilityState: MessageListScreenAccessibilityState,
    dispatchEvent: (MessageListEvent) -> Unit,
) {
    MessageListItem(
        message = message,
        showAccountIndicator = showAccountIndicator,
        preferences = preferences,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                stateDescription = accessibilityState.stateDescription(message)
            }
            .focusProperties {
                // TODO: Need improvement. Once the `MessageHomeActivity.onCustomKeyDown` is executed
                //  the focus go back to the toolbar's navigation button.
                //  We may replace the `MessageHomeActivity.onCustomKeyDown` with a modifier such
                //  as onPreviewKeyEvent in the future as well.
                onEnter = { dispatchEvent(MessageItemEvent.OnFocusEnter(message)) }
                onExit = { dispatchEvent(MessageItemEvent.OnFocusExit(message)) }
            },
        onClick = { dispatchEvent(MessageItemEvent.OnMessageClick(message)) },
        onLongClick = { dispatchEvent(MessageItemEvent.ToggleSelectMessages(message)) },
        onAvatarClick = { dispatchEvent(MessageItemEvent.ToggleSelectMessages(message)) },
        onFavouriteClick = { dispatchEvent(MessageItemEvent.ToggleFavourite(message)) },
    )
}

/** True until [focusUntil] passes; recomposes when it does so focus mode ends on its own. */
@Composable
private fun rememberIsFocusActive(focusUntil: Long): Boolean {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(focusUntil) {
        now = System.currentTimeMillis()
        if (focusUntil in (now + 1)..<FOCUS_UNTIL_TURNED_OFF) {
            delay(focusUntil - now)
            now = System.currentTimeMillis()
        }
    }
    return now < focusUntil
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberMessageListLazyState(
    state: MessageListState,
    dispatchEvent: (MessageListEvent) -> Unit,
): LazyListState {
    // expand the window of eagerly rendered list items to reduce scrolling jank
    val listState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.5f),
    )
    val latestPaging by rememberUpdatedState(state.metadata.paging)

    LaunchedEffect(listState, state.metadata.folder?.id) {
        snapshotFlow {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to total
        }
            .distinctUntilChanged()
            .collect { (lastVisible, total) ->
                val hasNextPage = total > 0 && lastVisible >= total - 1 && total > latestPaging.prefetchDistance
                if (!hasNextPage) return@collect
                val prefetchTriggerIndex = (total - 1 - latestPaging.prefetchDistance).coerceAtLeast(0)
                val nearEnd = lastVisible >= prefetchTriggerIndex

                if (nearEnd &&
                    latestPaging.phase != PaginationUi.Phase.Loading &&
                    !latestPaging.endReached
                ) {
                    dispatchEvent(MessageListEvent.LoadNextPage)
                }
            }
    }
    return listState
}

private suspend fun LazyListState.scrollToMessage(
    entries: List<SmartInboxEntry>,
    event: ScrollEvent.ScrollToMessage,
) {
    val (message, animated) = event
    val index = entries.indexOfFirst { it is SmartInboxEntry.Message && message.id == it.message.id }
        .takeIf { it >= 0 } ?: return
    val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()?.index ?: 0
    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
    if (index !in firstVisible..lastVisible) {
        if (animated) animateScrollToItem(index) else scrollToItem(index)
    }
}

@Composable
private fun MessageListScope.ScrollEventEffect(
    messages: ImmutableList<MessageItemUi>,
    entries: ImmutableList<SmartInboxEntry>,
    listState: LazyListState,
) {
    val currentMessages by rememberUpdatedState(messages)
    val currentEntries by rememberUpdatedState(entries)

    val scope = rememberCoroutineScope()
    LifecycleStartEffect(scrollEvents, listState) {
        val job = scope.launch {
            scrollEvents.collect { event ->
                when (event) {
                    is ScrollEvent.ScrollToMessage -> listState.scrollToMessage(currentEntries, event)
                }
            }
        }
        onStopOrDispose {
            job.cancel()
        }
    }

    // For configuration restoration
    LaunchedEffect(listState) {
        val activeMessage = currentMessages.firstOrNull { it.active }
        if (activeMessage != null) {
            listState.scrollToMessage(
                currentEntries,
                ScrollEvent.ScrollToMessage(activeMessage, animated = false),
            )
        }
    }
}
