package com.zaneschepke.wireguardautotunnel.ui.screens.settings.appearance.display

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV
import com.zaneschepke.wireguardautotunnel.ui.common.button.SheetRow
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.button.ThemedSwitch
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.AccentColorPickerDialog
import com.zaneschepke.wireguardautotunnel.ui.common.label.GroupLabel
import com.zaneschepke.wireguardautotunnel.ui.common.modifier.HideInsetFocusRing
import com.zaneschepke.wireguardautotunnel.ui.common.modifier.outsideFocusRing
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.CustomBottomSheet
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.SheetOption
import com.zaneschepke.wireguardautotunnel.ui.theme.AccentPresets
import com.zaneschepke.wireguardautotunnel.ui.theme.Aqua
import com.zaneschepke.wireguardautotunnel.ui.theme.DarkBackground
import com.zaneschepke.wireguardautotunnel.ui.theme.Theme
import com.zaneschepke.wireguardautotunnel.ui.theme.ThemeConfig
import com.zaneschepke.wireguardautotunnel.ui.theme.contentColorFor
import com.zaneschepke.wireguardautotunnel.ui.theme.supportsSystemColors
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState

private enum class DisplaySheet {
    Theme,
    DarkBackground,
}

@Composable
fun DisplayScreen(sharedViewModel: SharedAppViewModel = koinActivityViewModel()) {
    val appState by sharedViewModel.collectAsState()
    val config = appState.display.themeConfig
    var sheet by rememberSaveable { mutableStateOf<DisplaySheet?>(null) }
    var showColorPicker by rememberSaveable { mutableStateOf(false) }

    when (sheet) {
        DisplaySheet.Theme ->
            CustomBottomSheet(
                Theme.entries.map {
                    SheetOption(
                        it.icon(),
                        label = it.label(),
                        selected = it == config.theme,
                        onClick = {
                            sheet = null
                            sharedViewModel.setTheme(it)
                        },
                    )
                },
                title = stringResource(R.string.theme),
            ) {
                sheet = null
            }
        DisplaySheet.DarkBackground ->
            CustomBottomSheet(
                DarkBackground.entries.map {
                    SheetOption(
                        Icons.Outlined.DarkMode,
                        label = it.label(),
                        selected = it == config.darkBackground,
                        onClick = {
                            sheet = null
                            sharedViewModel.setDarkBackground(it)
                        },
                    )
                },
                title = stringResource(R.string.dark_background),
            ) {
                sheet = null
            }
        null -> Unit
    }

    if (showColorPicker) {
        AccentColorPickerDialog(
            initialColor = config.accent,
            onConfirm = { color ->
                showColorPicker = false
                sharedViewModel.setSeedColor(color.toSeed())
            },
            onDismiss = { showColorPicker = false },
        )
    }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column {
            GroupLabel(
                stringResource(R.string.theme),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SheetRow(
                icon = config.theme.icon(),
                title = stringResource(R.string.theme),
                value = config.theme.label(),
                onClick = { sheet = DisplaySheet.Theme },
            )
            SheetRow(
                icon = Icons.Outlined.DarkMode,
                title = stringResource(R.string.dark_background),
                value = config.darkBackground.label(),
                inactiveReason =
                    if (config.theme == Theme.LIGHT) {
                        stringResource(R.string.not_applied_in_light_mode)
                    } else null,
                onClick = { sheet = DisplaySheet.DarkBackground },
            )
        }
        Column {
            GroupLabel(
                stringResource(R.string.accent_color),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (supportsSystemColors) {
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.Wallpaper, contentDescription = null) },
                    title = stringResource(R.string.use_system_colors),
                    onClick = { sharedViewModel.setUseSystemColors(!config.useSystemColors) },
                    trailing = {
                        ThemedSwitch(
                            checked = config.useSystemColors,
                            onClick = { sharedViewModel.setUseSystemColors(it) },
                        )
                    },
                )
            }
            if (!config.systemColorsActive) {
                AccentSwatches(
                    config = config,
                    onSelect = { sharedViewModel.setSeedColor(it.toSeed()) },
                    onCustom = { showColorPicker = true },
                )
            }
        }
    }
}

private fun Color.toSeed(): Int? = toArgb().takeUnless { it == Aqua.toArgb() }

@Composable
private fun AccentSwatches(config: ThemeConfig, onSelect: (Color) -> Unit, onCustom: () -> Unit) {
    val isTv = LocalIsAndroidTV.current
    val current = config.accent.toArgb()
    val isCustom = AccentPresets.none { it.toArgb() == current }
    FlowRow(
        modifier =
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AccentPresets.forEach { color ->
            Swatch(
                color = color,
                selected = color.toArgb() == current,
                icon = Icons.Outlined.Check.takeIf { color.toArgb() == current },
                description = stringResource(R.string.accent_color),
                onClick = { onSelect(color) },
            )
        }
        // A color wheel can't be used with a remote, so TV gets the presets only
        if (!isTv) {
            Swatch(
                color = config.accent.takeIf { isCustom },
                selected = isCustom,
                icon = Icons.Outlined.Colorize,
                description = stringResource(R.string.choose_accent_color),
                onClick = onCustom,
            )
        }
    }
}

/** A round color swatch. Without a [color] it's an outlined button. */
@Composable
private fun Swatch(
    color: Color?,
    selected: Boolean,
    icon: ImageVector?,
    description: String,
    onClick: () -> Unit,
) {
    val outline = MaterialTheme.colorScheme.outline
    val ring = MaterialTheme.colorScheme.onSurface
    val interactionSource = remember { MutableInteractionSource() }
    // Material's ring would land on the selected swatch's border
    HideInsetFocusRing {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier.size(40.dp)
                    .outsideFocusRing(interactionSource, CircleShape)
                    .clip(CircleShape)
                    .then(
                        when {
                            color != null && selected ->
                                Modifier.background(color).border(2.dp, ring, CircleShape)
                            color != null -> Modifier.background(color)
                            else -> Modifier.border(1.dp, outline, CircleShape)
                        },
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        role = Role.RadioButton,
                        onClick = onClick,
                    )
                    .semantics {
                        contentDescription = description
                        this.selected = selected
                    },
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = color?.let { contentColorFor(it) } ?: outline,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun Theme.icon(): ImageVector =
    when (this) {
        Theme.SYSTEM -> Icons.Outlined.BrightnessAuto
        Theme.LIGHT -> Icons.Outlined.LightMode
        Theme.DARK -> Icons.Outlined.DarkMode
    }

@Composable
private fun Theme.label(): String =
    stringResource(
        when (this) {
            Theme.SYSTEM -> R.string.system
            Theme.LIGHT -> R.string.light
            Theme.DARK -> R.string.dark
        },
    )

@Composable
private fun DarkBackground.label(): String =
    stringResource(
        when (this) {
            DarkBackground.DEFAULT -> R.string.default_background
            DarkBackground.DARKER -> R.string.darker
            DarkBackground.DARKEST -> R.string.darkest
            DarkBackground.BLACK -> R.string.black
        },
    )
