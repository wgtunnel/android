package com.zaneschepke.wireguardautotunnel.ui.theme

import androidx.annotation.StyleRes
import com.zaneschepke.wireguardautotunnel.R

@StyleRes
fun ThemeConfig.splashTheme(): Int {
    if (systemColorsActive) {
        when {
            theme == Theme.LIGHT -> return R.style.Theme_App_Start_SystemColorsLight
            darkBackground == DarkBackground.DEFAULT ->
                return when (theme) {
                    Theme.SYSTEM -> R.style.Theme_App_Start_SystemColors
                    else -> R.style.Theme_App_Start_SystemColorsDark
                }
        }
    }
    return when (theme) {
        Theme.LIGHT -> R.style.Theme_App_Start_Light
        Theme.DARK ->
            when (darkBackground) {
                DarkBackground.DEFAULT -> R.style.Theme_App_Start_Dark
                DarkBackground.DARKER -> R.style.Theme_App_Start_Darker
                DarkBackground.DARKEST -> R.style.Theme_App_Start_Darkest
                DarkBackground.BLACK -> R.style.Theme_App_Start_Black
            }
        Theme.SYSTEM ->
            when (darkBackground) {
                DarkBackground.DEFAULT -> R.style.Theme_App_Start
                DarkBackground.DARKER -> R.style.Theme_App_Start_SystemDarker
                DarkBackground.DARKEST -> R.style.Theme_App_Start_SystemDarkest
                DarkBackground.BLACK -> R.style.Theme_App_Start_SystemBlack
            }
    }
}
