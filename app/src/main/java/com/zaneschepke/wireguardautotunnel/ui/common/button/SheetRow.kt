package com.zaneschepke.wireguardautotunnel.ui.common.button

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText

@Composable
fun SheetRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    inactiveReason: String? = null,
    // Opens a screen rather than a sheet
    navigates: Boolean = false,
) {
    SurfaceRow(
        leading = { Icon(icon, contentDescription = null) },
        title = title,
        description = { DescriptionText(value) },
        inactiveReason = inactiveReason,
        trailing = { modifier ->
            if (navigates) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = modifier,
                )
            } else {
                IconButton(onClick = onClick, modifier) {
                    Icon(
                        Icons.Outlined.ExpandMore,
                        contentDescription = stringResource(R.string.select),
                    )
                }
            }
        },
        onClick = onClick,
    )
}
