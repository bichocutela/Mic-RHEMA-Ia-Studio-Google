package com.aistudio.micrhema

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Reports display modes only. It never requests a mode, overrides battery saver, or measures app FPS. */
internal data class DisplayRefreshSummary(
    val activeHz: Int?,
    val panelModesHz: List<Int>
) {
    companion object {
        private fun rate(value: Float?): Int? =
            value?.takeIf { it.isFinite() && it in 1f..1000f }?.roundToInt()

        fun from(active: Float?, modes: List<Float>): DisplayRefreshSummary =
            DisplayRefreshSummary(rate(active), modes.mapNotNull(::rate).distinct().sorted())
    }
}

private fun summaryFor(display: Display?): DisplayRefreshSummary {
    if (display == null || !display.isValid) return DisplayRefreshSummary.from(null, emptyList())
    return runCatching {
        val mode = display.mode
        val rates = display.supportedModes
            .filter { it.physicalWidth == mode.physicalWidth && it.physicalHeight == mode.physicalHeight }
            .map { it.refreshRate }
        DisplayRefreshSummary.from(display.refreshRate, rates)
    }.getOrDefault(DisplayRefreshSummary.from(null, emptyList()))
}

@Composable
internal fun DisplayRefreshInformation() {
    val view = LocalView.current
    var info by remember(view) { mutableStateOf(summaryFor(view.display)) }
    DisposableEffect(view) {
        val manager = view.context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val handler = Handler(Looper.getMainLooper())
        fun refresh() { info = summaryFor(view.display) }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) { refresh() }
            override fun onDisplayRemoved(displayId: Int) { refresh() }
            override fun onDisplayChanged(displayId: Int) {
                if (view.display?.displayId == displayId) refresh()
            }
        }
        val attach = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { refresh() }
            override fun onViewDetachedFromWindow(v: View) { info = DisplayRefreshSummary.from(null, emptyList()) }
        }
        view.addOnAttachStateChangeListener(attach)
        val registered = runCatching { manager?.registerDisplayListener(listener, handler); manager != null }.getOrDefault(false)
        refresh()
        onDispose {
            view.removeOnAttachStateChangeListener(attach)
            if (registered) runCatching { manager?.unregisterDisplayListener(listener) }
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text("Fluidez da tela", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text("Automática (controlada pelo Android)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        Text(
            "Taxa informada pelo sistema: " + (info.activeHz?.let { it.toString() + " Hz" } ?: "Indisponível"),
            style = MaterialTheme.typography.bodySmall
        )
        if (info.panelModesHz.isNotEmpty()) {
            Text("Modos do painel nesta resolução: " + info.panelModesHz.joinToString(" / ") { it.toString() } + " Hz",
                style = MaterialTheme.typography.bodySmall)
        }
        Text("O Android pode ajustar a frequência conforme a atividade, a configuração da tela e a economia de bateria. Hz da tela não é FPS do aplicativo.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
