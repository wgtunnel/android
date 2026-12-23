package com.zaneschepke.wireguardautotunnel.ui.common.button

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV
import com.zaneschepke.wireguardautotunnel.ui.common.modifier.HideInsetFocusRing
import com.zaneschepke.wireguardautotunnel.ui.common.modifier.OutsideFocusRingExtent
import com.zaneschepke.wireguardautotunnel.ui.common.modifier.outsideFocusRing
import com.zaneschepke.wireguardautotunnel.ui.theme.Disabled

@Composable
fun ThemedSwitch(
    checked: Boolean,
    onClick: (checked: Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    // Material's ring is drawn over the track's own border, where it can't be seen
    HideInsetFocusRing {
        Switch(
            checked,
            { onClick(it) },
            modifier =
                modifier
                    .then(
                        // Room for the ring, as rows clip their content
                        if (LocalIsAndroidTV.current) {
                            Modifier.padding(horizontal = OutsideFocusRingExtent)
                        } else {
                            Modifier
                        },
                    )
                    .outsideFocusRing(interactionSource, CircleShape, TRACK_SIZE),
            enabled = enabled,
            interactionSource = interactionSource,
            colors =
                SwitchDefaults.colors()
                    .copy(
                        checkedThumbColor = MaterialTheme.colorScheme.surface,
                        checkedIconColor = MaterialTheme.colorScheme.surface,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                        uncheckedIconColor = MaterialTheme.colorScheme.outline,
                        disabledUncheckedBorderColor = Disabled,
                        disabledUncheckedThumbColor = Disabled,
                        disabledUncheckedIconColor = Disabled,
                    ),
        )
    }
}

// Material's switch track
private val TRACK_SIZE = DpSize(52.dp, 32.dp)
