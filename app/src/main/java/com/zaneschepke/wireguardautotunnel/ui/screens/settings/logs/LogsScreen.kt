package com.zaneschepke.wireguardautotunnel.ui.screens.settings.logs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dokar.sonner.ToastType
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.EmptyStateHeader
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.logs.components.LogList
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.logs.components.LogsBottomSheet
import com.zaneschepke.wireguardautotunnel.ui.sideeffect.LocalSideEffect
import com.zaneschepke.wireguardautotunnel.util.StringValue
import com.zaneschepke.wireguardautotunnel.viewmodel.LoggerViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun LogsScreen(
    viewModel: LoggerViewModel = koinViewModel(),
    sharedViewModel: SharedAppViewModel = koinActivityViewModel(),
) {
    val loggerState by viewModel.collectAsState()

    if (loggerState.isLoading) return

    val lazyColumnListState = rememberLazyListState()
    var isAutoScrolling by rememberSaveable { mutableStateOf(true) }
    var showLogsSheet by rememberSaveable { mutableStateOf(false) }

    sharedViewModel.collectSideEffect { sideEffect ->
        if (sideEffect is LocalSideEffect.Sheet.LoggerActions) showLogsSheet = true
    }

    // Keyed on the newest line, since the count stops changing once the buffer is full
    val newestId = loggerState.messages.lastOrNull()?.id
    LaunchedEffect(newestId, isAutoScrolling) {
        if (isAutoScrolling && newestId != null) {
            lazyColumnListState.scrollToItem(loggerState.messages.lastIndex)
        }
    }

    // Only the user's own scrolling stops following new lines, not old ones dropping off the top
    LaunchedEffect(lazyColumnListState) {
        launch {
            lazyColumnListState.interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is DragInteraction.Start -> isAutoScrolling = false
                    is DragInteraction.Stop,
                    is DragInteraction.Cancel ->
                        if (!lazyColumnListState.canScrollForward) isAutoScrolling = true
                }
            }
        }
        snapshotFlow { lazyColumnListState.canScrollForward }
            .collect { canScrollForward -> if (!canScrollForward) isAutoScrolling = true }
    }

    if (showLogsSheet) {
        LogsBottomSheet(
            onExport = { uri ->
                viewModel.exportLogs(uri)
                showLogsSheet = false
            },
            onDelete = {
                viewModel.deleteLogs()
                showLogsSheet = false
            },
            onCanceled = {
                sharedViewModel.showSnackMessage(
                    StringValue.StringResource(R.string.export_canceled),
                    ToastType.Warning,
                )
                showLogsSheet = false
            },
            onDismiss = { showLogsSheet = false },
        )
    }

    AnimatedContent(
        targetState = loggerState.messages.isEmpty(),
        transitionSpec = {
            fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(200))
        },
        label = "LogsContentTransition",
    ) { isEmpty ->
        if (isEmpty) {
            // offset from the top by a share of the window height, so it lines up with the tunnels
            // empty state and doesn't move when the bottom bar returns during back navigation
            val windowHeight =
                with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
            Box(
                modifier = Modifier.fillMaxSize().padding(top = windowHeight * 0.2f),
                contentAlignment = Alignment.TopCenter,
            ) {
                EmptyStateHeader(
                    icon = rememberVectorPainter(Icons.AutoMirrored.Outlined.Article),
                    title = stringResource(R.string.no_logs_yet),
                    message = stringResource(R.string.logs_empty_hint),
                    modifier = Modifier.padding(horizontal = 40.dp),
                )
            }
        } else {
            LogList(
                logs = loggerState.messages,
                lazyColumnListState = lazyColumnListState,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
