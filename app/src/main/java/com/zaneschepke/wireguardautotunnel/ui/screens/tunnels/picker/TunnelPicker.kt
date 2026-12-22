package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelGroup
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.label.GroupLabel
import com.zaneschepke.wireguardautotunnel.ui.common.scroll.appScrollbar
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.common.textbox.ConfigurationTextBox

/** A row above the tunnels, like "None" or "Default". Hidden while searching. */
data class PickerTopRow(
    val title: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
    val description: String? = null,
)

private sealed interface PickerItem {
    val key: String

    data class Header(val group: TunnelGroup) : PickerItem {
        override val key = "group-${group.id}"
    }

    data class Tunnel(val tunnel: TunnelConfig, val indented: Boolean) : PickerItem {
        override val key = "tunnel-${tunnel.id}"
    }
}

/**
 * The searchable list behind every tunnel picker. [tunnels] are shown in the order given, under
 * their group's name unless searching.
 */
@Composable
fun TunnelPicker(
    tunnels: List<TunnelConfig>,
    groups: List<TunnelGroup>,
    onPick: (TunnelConfig) -> Unit,
    modifier: Modifier = Modifier,
    isSelected: (TunnelConfig) -> Boolean = { false },
    enabled: (TunnelConfig) -> Boolean = { true },
    icon: ImageVector = Icons.Outlined.Dns,
    topRow: PickerTopRow? = null,
    header: (@Composable () -> Unit)? = null,
    description: @Composable (TunnelConfig) -> String? = { null },
    inactiveReason: @Composable (TunnelConfig) -> String? = { null },
    trailing: (@Composable (TunnelConfig) -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val searching = query.isNotBlank()
    val focusManager = LocalFocusManager.current

    val items: List<PickerItem> =
        remember(tunnels, groups, query) {
            if (searching) {
                tunnels
                    .filter { it.name.contains(query.trim(), ignoreCase = true) }
                    .map { PickerItem.Tunnel(it, indented = false) }
            } else {
                val groupsById = groups.associateBy { it.id }
                buildList {
                    var currentGroup: Int? = null
                    tunnels.forEach { tunnel ->
                        val group = tunnel.groupId?.let(groupsById::get)
                        if (group != null && group.id != currentGroup) add(PickerItem.Header(group))
                        currentGroup = group?.id
                        add(PickerItem.Tunnel(tunnel, indented = group != null))
                    }
                }
            }
        }

    val listState = rememberLazyListState()

    Column(modifier = modifier.fillMaxSize().imePadding()) {
        ConfigurationTextBox(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
            value = query,
            onValueChange = { query = it },
            label = stringResource(R.string.search),
            hint = stringResource(R.string.search),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            trailing = { trailingModifier ->
                if (searching) {
                    IconButton(onClick = { query = "" }, modifier = trailingModifier) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.clear))
                    }
                } else {
                    Icon(Icons.Outlined.Search, null, modifier = trailingModifier)
                }
            },
        )
        LazyColumn(
            state = listState,
            modifier =
                Modifier.fillMaxSize()
                    .overscroll(rememberOverscrollEffect())
                    .appScrollbar(listState.scrollIndicatorState, Orientation.Vertical),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            flingBehavior = ScrollableDefaults.flingBehavior(),
        ) {
            if (header != null) item(key = "header") { header() }
            if (topRow != null && !searching) {
                item(key = "top") {
                    SurfaceRow(
                        leading = { Icon(topRow.icon, contentDescription = null) },
                        title = topRow.title,
                        description = topRow.description?.let { { DescriptionText(it) } },
                        trailing = if (topRow.selected) { m -> SelectedIcon(m) } else null,
                        onClick = topRow.onClick,
                    )
                }
            }
            if (searching && items.isEmpty()) {
                item(key = "empty") {
                    DescriptionText(
                        stringResource(R.string.no_tunnels_match),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            items(items, key = { it.key }) { item ->
                when (item) {
                    is PickerItem.Header ->
                        GroupLabel(
                            item.group.name,
                            Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
                        )
                    is PickerItem.Tunnel -> {
                        val tunnel = item.tunnel
                        val selected = isSelected(tunnel)
                        val text = description(tunnel)
                        SurfaceRow(
                            modifier =
                                if (item.indented) Modifier.padding(start = 16.dp) else Modifier,
                            leading = { Icon(icon, contentDescription = null) },
                            title = tunnel.name,
                            description = text?.let { { DescriptionText(it) } },
                            enabled = enabled(tunnel),
                            inactiveReason = inactiveReason(tunnel),
                            trailing =
                                when {
                                    trailing != null -> { _ ->
                                        trailing(tunnel)
                                    }
                                    selected -> { m ->
                                        SelectedIcon(m)
                                    }
                                    else -> null
                                },
                            onClick = { onPick(tunnel) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedIcon(modifier: Modifier) {
    Icon(
        Icons.Outlined.Check,
        contentDescription = stringResource(R.string.selected),
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}
