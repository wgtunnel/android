package com.zaneschepke.wireguardautotunnel.ui.screens.settings.appearance.language

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.util.LocaleUtil
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import java.text.Collator
import org.koin.compose.viewmodel.koinActivityViewModel

@Composable
fun LanguageScreen(sharedViewModel: SharedAppViewModel = koinActivityViewModel()) {

    val collator = Collator.getInstance(LocalLocale.current.platformLocale)
    val locales =
        LocaleUtil.supportedLocales.map {
            val tag = it.replace("_", "-")
            java.util.Locale.forLanguageTag(tag)
        }

    val sortedLocales =
        remember(locales) {
            locales.sortedWith(compareBy(collator) { it.getDisplayName(it) }).toList()
        }

    val lazyListState = rememberLazyListState()

    val currentLocale = AppCompatDelegate.getApplicationLocales().get(0)

    val selectedTag =
        remember(currentLocale, sortedLocales) {
            currentLocale?.let { current ->
                (sortedLocales.firstOrNull { it.toLanguageTag() == current.toLanguageTag() }
                        ?: sortedLocales.firstOrNull { it.language == current.language })
                    ?.toLanguageTag()
            }
        }

    val selectedIndex =
        remember(selectedTag, sortedLocales) {
            if (selectedTag == null) 0
            else sortedLocales.indexOfFirst { it.toLanguageTag() == selectedTag } + 1
        }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            lazyListState.scrollToItem(selectedIndex)
        }
    }

    LazyColumn(
        state = lazyListState,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        item {
            SurfaceRow(
                title = stringResource(R.string.automatic),
                trailing =
                    if (currentLocale == null) {
                        {
                            Icon(
                                Icons.Outlined.Check,
                                stringResource(id = R.string.selected),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else null,
                onClick = { sharedViewModel.setLocale(LocaleUtil.OPTION_PHONE_LANGUAGE) },
            )
        }
        items(sortedLocales, key = { it }) { locale ->
            val buttonText =
                locale.getDisplayName(locale).replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(locale) else it.toString()
                }
            SurfaceRow(
                title = buttonText,
                trailing =
                    if (selectedTag == locale.toLanguageTag()) {
                        {
                            Icon(
                                Icons.Outlined.Check,
                                stringResource(id = R.string.selected),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else null,
                onClick = { sharedViewModel.setLocale(locale.toLanguageTag()) },
            )
        }
    }
}
