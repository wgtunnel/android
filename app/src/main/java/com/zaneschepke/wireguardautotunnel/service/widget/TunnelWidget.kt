package com.zaneschepke.wireguardautotunnel.service.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.zaneschepke.wireguardautotunnel.MainActivity
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.lock.PinGateActivity
import com.zaneschepke.wireguardautotunnel.ui.state.DisplayTunnelState
import com.zaneschepke.wireguardautotunnel.ui.theme.BalticSea
import com.zaneschepke.wireguardautotunnel.ui.theme.ThemeConfig
import com.zaneschepke.wireguardautotunnel.ui.theme.colorSchemeFor
import kotlinx.coroutines.flow.first

class TunnelWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TunnelWidget()
}

class TunnelWidget : GlanceAppWidget() {

    override val sizeMode =
        SizeMode.Responsive(setOf(COMPACT, ROW, CARD, CARD_WIDE, CARD_WITH_LIST))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = TunnelWidgetStateSource.flow.first()
        provideContent {
            val flow = remember { TunnelWidgetStateSource.flow }
            val state by flow.collectAsState(initial)
            WidgetTheme(state.themeConfig) { WidgetContent(state) }
        }
    }

    companion object {
        private val COMPACT = DpSize(48.dp, 48.dp)
        private val ROW = DpSize(150.dp, 48.dp)
        private val CARD = DpSize(110.dp, 110.dp)
        private val CARD_WIDE = DpSize(150.dp, 110.dp)
        private val CARD_WITH_LIST = DpSize(150.dp, 220.dp)

        fun isCompact(size: DpSize) = size.width < CARD.width || size.height < CARD.height

        fun isRow(size: DpSize) = size.height < CARD.height && size.width >= ROW.width

        fun hasList(size: DpSize) = size.height >= CARD_WITH_LIST.height

        /** Room for the auto-tunnel and kill switch buttons beside power */
        fun hasToggles(size: DpSize) = size.width >= CARD_WIDE.width
    }
}

@Composable
private fun WidgetTheme(config: ThemeConfig, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors =
        remember(config) {
            ColorProviders(
                light = colorSchemeFor(config, context, systemDark = false).first,
                dark = colorSchemeFor(config, context, systemDark = true).first,
            )
        }
    GlanceTheme(colors = colors, content = content)
}

@Composable
private fun WidgetContent(state: TunnelWidgetState) {
    val size = LocalSize.current
    val root =
        GlanceModifier.fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(CORNER_RADIUS)
            .background(GlanceTheme.colors.surface)
    when {
        TunnelWidget.isRow(size) ->
            Row(root.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PowerButton(state, GlanceModifier.size(40.dp))
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight().clickable(primaryAction(state))) {
                    Title(state, 14)
                    StatusLine(state)
                }
            }
        TunnelWidget.isCompact(size) ->
            Box(root.padding(6.dp), contentAlignment = Alignment.Center) {
                PowerButton(state, GlanceModifier.fillMaxSize())
            }
        else ->
            Column(root.padding(14.dp)) {
                Row(
                    GlanceModifier.fillMaxWidth().clickable(openApp()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.qs_logo),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                        modifier = GlanceModifier.size(18.dp),
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    StatusLine(state)
                }
                Spacer(GlanceModifier.height(8.dp))
                Title(state, 18)
                if (TunnelWidget.hasList(size) && state.tunnels.size > 1) {
                    Spacer(GlanceModifier.height(10.dp))
                    TunnelList(state, GlanceModifier.defaultWeight())
                } else {
                    Spacer(GlanceModifier.defaultWeight())
                }
                Spacer(GlanceModifier.height(10.dp))
                ControlRow(state, showToggles = TunnelWidget.hasToggles(size))
            }
    }
}

@Composable
private fun PowerButton(state: TunnelWidgetState, modifier: GlanceModifier) {
    val accent = state.overall?.let { ColorProvider(it.asColor()) }
    Box(
        modifier
            .cornerRadius(CORNER_RADIUS)
            .background(accent ?: GlanceTheme.colors.secondaryContainer)
            .clickable(primaryAction(state)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(if (accent != null) R.drawable.vpn_on else R.drawable.vpn_off),
            contentDescription = primaryLabel(state),
            colorFilter =
                ColorFilter.tint(
                    if (accent != null) ColorProvider(BalticSea)
                    else GlanceTheme.colors.onSecondaryContainer,
                ),
            modifier = GlanceModifier.size(24.dp),
        )
    }
}

@Composable
private fun Title(state: TunnelWidgetState, sizeSp: Int) {
    val context = LocalContext.current
    val names = state.active.map { it.name }.ifEmpty { state.quickStartNames }
    val text =
        when {
            state.tunnels.isEmpty() -> context.getString(R.string.no_tunnels_yet)
            names.size == 1 -> names.first()
            names.isEmpty() -> context.getString(R.string.tunnel_control)
            else ->
                context.resources.getQuantityString(
                    R.plurals.group_tunnel_count,
                    names.size,
                    names.size,
                )
        }
    Text(
        text = text,
        maxLines = 1,
        style =
            TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = sizeSp.sp,
                fontWeight = FontWeight.Medium,
            ),
    )
}

@Composable
private fun StatusLine(state: TunnelWidgetState) {
    val context = LocalContext.current
    val status = state.overall ?: DisplayTunnelState.Disconnected
    Text(
        text = status.asLocalizedString(context),
        maxLines = 1,
        style =
            TextStyle(
                color =
                    if (state.overall != null) ColorProvider(status.asColor())
                    else GlanceTheme.colors.outline,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
    )
}

@Composable
private fun TunnelList(state: TunnelWidgetState, modifier: GlanceModifier) {
    val context = LocalContext.current
    LazyColumn(modifier.fillMaxWidth()) {
        items(state.tunnels, itemId = { it.id.toLong() }) { tunnel ->
            val action =
                if (tunnel.isActive) WidgetAction.Disconnect(tunnel.id)
                else WidgetAction.Connect(tunnel.id)
            Row(
                GlanceModifier.fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clickable(action.toGlanceAction(context, state.lockEnabled)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    GlanceModifier.size(8.dp)
                        .cornerRadius(4.dp)
                        .background(
                            tunnel.state?.let { ColorProvider(it.asColor()) }
                                ?: GlanceTheme.colors.outline,
                        ),
                ) {}
                Spacer(GlanceModifier.width(10.dp))
                Text(
                    text = tunnel.name,
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style =
                        TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight =
                                if (tunnel.isActive) FontWeight.Medium else FontWeight.Normal,
                        ),
                )
            }
        }
    }
}

@Composable
private fun ControlRow(state: TunnelWidgetState, showToggles: Boolean) {
    val context = LocalContext.current
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ControlButton(
            icon = if (state.overall != null) R.drawable.vpn_on else R.drawable.vpn_off,
            label = primaryLabel(state),
            on = state.overall != null,
            onColor = state.overall?.let { ColorProvider(it.asColor()) },
            action = primaryAction(state),
            modifier = GlanceModifier.defaultWeight(),
        )
        if (!showToggles) return@Row
        Spacer(GlanceModifier.width(8.dp))
        ControlButton(
            icon = R.drawable.ic_widget_bolt,
            label =
                context.getString(
                    if (state.autoTunnelActive) R.string.stop_auto else R.string.start_auto,
                ),
            on = state.autoTunnelActive,
            action = WidgetAction.ToggleAutoTunnel.toGlanceAction(context, state.lockEnabled),
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(GlanceModifier.width(8.dp))
        ControlButton(
            icon = R.drawable.ic_widget_lock,
            label = context.getString(R.string.widget_kill_switch),
            on = state.killSwitchEnabled,
            action = killSwitchAction(context, state.lockEnabled),
            modifier = GlanceModifier.defaultWeight(),
        )
    }
}

/** A round button, filled while what it controls is on */
@Composable
private fun ControlButton(
    icon: Int,
    label: String,
    on: Boolean,
    action: Action,
    modifier: GlanceModifier,
    onColor: ColorProvider? = null,
) {
    Box(
        modifier
            .height(44.dp)
            .cornerRadius(22.dp)
            .background(
                if (on) onColor ?: GlanceTheme.colors.primary
                else GlanceTheme.colors.secondaryContainer,
            )
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = label,
            colorFilter =
                ColorFilter.tint(
                    when {
                        !on -> GlanceTheme.colors.onSecondaryContainer
                        onColor != null -> ColorProvider(BalticSea)
                        else -> GlanceTheme.colors.onPrimary
                    },
                ),
            modifier = GlanceModifier.size(22.dp),
        )
    }
}

@Composable
private fun primaryLabel(state: TunnelWidgetState): String {
    val context = LocalContext.current
    return context.getString(
        when {
            state.tunnels.isEmpty() -> R.string.add_tunnel
            state.active.isNotEmpty() -> R.string.widget_disconnect
            else -> R.string.widget_connect
        },
    )
}

@Composable
private fun primaryAction(state: TunnelWidgetState): Action {
    val context = LocalContext.current
    return when {
        state.tunnels.isEmpty() -> openApp()
        state.active.isNotEmpty() ->
            WidgetAction.Disconnect(null).toGlanceAction(context, state.lockEnabled)
        else -> WidgetAction.Connect(null).toGlanceAction(context, state.lockEnabled)
    }
}

private fun openApp(): Action = actionStartActivity<MainActivity>()

/** Opens the kill switch question, behind the app lock when that is on */
private fun killSwitchAction(context: Context, lockEnabled: Boolean): Action =
    actionStartActivity(
        if (lockEnabled) {
            PinGateActivity.intent(context, PinGateActivity.Action.WIDGET_KILL_SWITCH)
        } else {
            WidgetKillSwitchActivity.intent(context)
        },
    )

/**
 * With app lock on, the action goes through the PIN screen first, like the tile. Never use lambda
 * clicks for tunnel actions as those run through the exported widget receiver.
 */
private fun WidgetAction.toGlanceAction(context: Context, lockEnabled: Boolean): Action =
    if (lockEnabled) {
        actionStartActivity(
            PinGateActivity.intent(context, PinGateActivity.Action.WIDGET, intent(context)),
        )
    } else {
        actionSendBroadcast(intent(context))
    }

private val CORNER_RADIUS = 24.dp
