package com.zaneschepke.wireguardautotunnel.ui.screens.pin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod

val LocalAppLocked = compositionLocalOf { false }

@Composable
fun PinLockOverlay(active: Boolean, method: AppLockMethod, backKey: Any?, onBack: () -> Unit) {
    Box(
        modifier =
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                // Hit by every touch, so nothing beneath the lock receives one
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                // While fading out after unlock, screen readers move on to the app
                .then(if (active) Modifier else Modifier.clearAndSetSemantics {}),
    ) {
        when (method) {
            AppLockMethod.PIN -> PinLockScreen()
            AppLockMethod.DEVICE -> DeviceLockScreen()
        }
    }
    if (active) key(backKey) { BackHandler(onBack = onBack) }
}
