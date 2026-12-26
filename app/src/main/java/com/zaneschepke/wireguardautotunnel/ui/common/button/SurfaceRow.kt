package com.zaneschepke.wireguardautotunnel.ui.common.button

import android.view.KeyEvent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV
import com.zaneschepke.wireguardautotunnel.ui.theme.Disabled
import com.zaneschepke.wireguardautotunnel.ui.theme.selectedTint

@Composable
fun SurfaceRow(
    title: AnnotatedString,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    description: @Composable (() -> Unit)? = null,
    inactiveReason: String? = null,
    link: RowLink? = null,
    expandedContent: @Composable (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable ((Modifier) -> Unit)? = null,
    trailingOutsideClickTarget: Boolean = false,
    requestInitialFocus: Boolean = false,
) {
    val density = LocalDensity.current
    val isTv = LocalIsAndroidTV.current
    var leadingPadding by remember { mutableStateOf(0.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val mainFocusRequester = remember { FocusRequester() }
    val trailingFocusRequester = remember { FocusRequester() }
    if (requestInitialFocus && isTv) {
        LaunchedEffect(Unit) { mainFocusRequester.requestFocus() }
    }

    val trailingFirst = isTv && trailingOutsideClickTarget && trailing != null
    val trailingModifier =
        Modifier.focusRequester(trailingFocusRequester).focusProperties {
            if (onClick != null) {
                left = mainFocusRequester
            }
            if (trailingFirst) right = FocusRequester.Cancel
        }

    Column(
        modifier =
            modifier
                .then(
                    if (trailingFirst) {
                        Modifier.focusProperties {
                                onEnter = {
                                    if (
                                        requestedFocusDirection == FocusDirection.Up ||
                                            requestedFocusDirection == FocusDirection.Down
                                    ) {
                                        trailingFocusRequester.requestFocus()
                                    }
                                }
                            }
                            .focusGroup()
                    } else {
                        Modifier
                    },
                )
                .fillMaxWidth()
                .indication(interactionSource, ripple())
                .background(
                    if (!selected) MaterialTheme.colorScheme.surface
                    else MaterialTheme.colorScheme.selectedTint,
                )
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .defaultMinSize(minHeight = 42.dp)
                .animateContentSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
        ) {
            Row(
                modifier =
                    Modifier.weight(1f)
                        .onKeyEvent { event ->
                            if (onLongClick == null || isTv) {
                                if (
                                    event.key == Key.DirectionCenter &&
                                        event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                                ) {
                                    // Consume the down event to prevent the default long press
                                    // behavior
                                    return@onKeyEvent true
                                }
                            }
                            false
                        }
                        .focusRequester(mainFocusRequester)
                        .focusProperties {
                            if (onClick != null) {
                                right = trailingFocusRequester
                            }
                        }
                        .run {
                            if (onClick != null) {
                                combinedClickable(
                                    onClick = onClick,
                                    onLongClick = onLongClick,
                                    enabled = enabled,
                                    interactionSource = interactionSource,
                                    indication = null,
                                )
                            } else {
                                this
                            }
                        }
                        .run {
                            if (onClick != null) {
                                focusable()
                            } else {
                                this
                            }
                        },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                if (leading != null) {
                    Row(
                        modifier =
                            Modifier.onSizeChanged {
                                leadingPadding = with(density) { it.width.toDp() }
                            },
                    ) {
                        leading()
                        Spacer(modifier = Modifier.width(16.dp))
                    }
                }
                Column(
                    modifier = Modifier.padding(end = 16.dp).weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else Disabled,
                    )
                    if (description != null) {
                        description()
                    }
                    if (inactiveReason != null) {
                        RowNote(Icons.Outlined.Info, AnnotatedString(inactiveReason))
                    }
                    // The D-pad can't reach text links, and most TVs have no browser to open them
                    if (link != null && !isTv) {
                        RowNote(
                            Icons.AutoMirrored.Outlined.MenuBook,
                            buildAnnotatedString {
                                withLink(LinkAnnotation.Url(link.url)) { append(link.text) }
                            },
                        )
                    }
                }
                if (trailing != null && !trailingOutsideClickTarget) {
                    trailing(trailingModifier)
                }
            }
            if (trailing != null && trailingOutsideClickTarget) {
                trailing(trailingModifier)
            }
        }
        if (expandedContent != null) {
            Row(modifier = Modifier.fillMaxWidth().padding(start = leadingPadding, top = 4.dp)) {
                expandedContent()
            }
        }
    }
}

@Composable
fun SurfaceRow(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    description: @Composable (() -> Unit)? = null,
    inactiveReason: String? = null,
    link: RowLink? = null,
    expandedContent: @Composable (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable ((Modifier) -> Unit)? = null,
    trailingOutsideClickTarget: Boolean = false,
    requestInitialFocus: Boolean = false,
) {
    SurfaceRow(
        title = AnnotatedString(title),
        onClick = onClick,
        description = description,
        inactiveReason = inactiveReason,
        link = link,
        expandedContent = expandedContent,
        onLongClick = onLongClick,
        enabled = enabled,
        selected = selected,
        leading = leading,
        trailing = trailing,
        trailingOutsideClickTarget = trailingOutsideClickTarget,
        requestInitialFocus = requestInitialFocus,
        modifier = modifier,
    )
}

data class RowLink(val text: String, val url: String)

@Composable
private fun RowNote(icon: ImageVector, note: AnnotatedString) {
    // Inline so wrapped lines start under the icon, like the rest of the description
    val text = buildAnnotatedString {
        // Blank so screen readers read only the note
        appendInlineContent(NOTE_ICON_ID, " ")
        append(" ")
        append(note)
    }
    val iconContent =
        InlineTextContent(Placeholder(14.sp, 14.sp, PlaceholderVerticalAlign.TextCenter)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    Text(
        text = text,
        inlineContent = mapOf(NOTE_ICON_ID to iconContent),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

private const val NOTE_ICON_ID = "row_note_icon"
