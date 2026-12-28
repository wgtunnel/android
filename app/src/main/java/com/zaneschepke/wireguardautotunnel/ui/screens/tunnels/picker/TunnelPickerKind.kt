package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker

import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.zaneschepke.wireguardautotunnel.R
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class TunnelPickerKind(@param:StringRes val titleRes: Int) {
    ENTRY(R.string.entry_tunnel),
    FALLBACKS(R.string.fallback_tunnels),
    MOBILE_DATA(R.string.preferred_tunnel),
    ETHERNET(R.string.preferred_tunnel),
    WIFI(R.string.tunnel_mapping),
    COPY_SPLIT(R.string.copy_from),
    COPY_CONFIG(R.string.replace_config);

    val isAutoTunnel: Boolean
        get() = this == MOBILE_DATA || this == ETHERNET || this == WIFI
}
