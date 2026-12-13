package com.zaneschepke.wireguardautotunnel.service.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import co.touchlab.kermit.Logger
import com.zaneschepke.wireguardautotunnel.di.Scope
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.qualifier.named

private val log = Logger.withTag("TunnelWidgetRefresher")

object TunnelWidgetRefresher : KoinComponent {
    private val applicationScope: CoroutineScope by inject(named(Scope.APPLICATION))
    private val requests = MutableSharedFlow<Context>(extraBufferCapacity = 1)

    @OptIn(FlowPreview::class)
    private val collector by lazy {
        applicationScope.launch {
            requests.debounce(500.milliseconds).collect { context ->
                runCatching {
                    val placed =
                        GlanceAppWidgetManager(context)
                            .getGlanceIds(TunnelWidget::class.java)
                            .isNotEmpty()
                    if (placed) TunnelWidget().updateAll(context)
                }
                    .onFailure { log.w(it) { "Tunnel widget refresh failed" } }
            }
        }
    }

    fun refresh(context: Context) {
        collector
        requests.tryEmit(context.applicationContext)
    }
}
