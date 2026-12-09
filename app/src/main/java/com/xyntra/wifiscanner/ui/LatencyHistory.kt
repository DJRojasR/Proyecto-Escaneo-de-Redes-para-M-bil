package com.xyntra.wifiscanner.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.xyntra.wifiscanner.i18n.tr
import org.json.JSONArray
import org.json.JSONObject

/** Una sesión del monitor de latencia ya terminada, para el historial. */
data class LatencySession(
    val at: Long,
    val seconds: Int,
    val routerAvg: Long?,
    val internetAvg: Long?,
    val routerLoss: Int,
    val internetLoss: Int,
)

/**
 * Historial del monitor de latencia: cada vez que sales de la pantalla se guarda un resumen
 * de la medición (promedios y pérdida). Se guardan las últimas [MAX] en el teléfono.
 */
object LatencyHistory {
    private const val PREFS = "latency_history"
    private const val KEY = "sessions"
    private const val MAX = 40

    fun load(context: Context): List<LatencySession> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                LatencySession(
                    at = o.getLong("at"),
                    seconds = o.optInt("s"),
                    routerAvg = o.optLong("r", -1).takeIf { it >= 0 },
                    internetAvg = o.optLong("i", -1).takeIf { it >= 0 },
                    routerLoss = o.optInt("rl"),
                    internetLoss = o.optInt("il"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, s: LatencySession) {
        val list = (load(context) + s).takeLast(MAX)
        val arr = JSONArray()
        list.forEach { x ->
            arr.put(
                JSONObject()
                    .put("at", x.at).put("s", x.seconds)
                    .put("r", x.routerAvg ?: -1).put("i", x.internetAvg ?: -1)
                    .put("rl", x.routerLoss).put("il", x.internetLoss)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}

/** Tarjeta con el gráfico de las últimas mediciones y la lista de cada una. */
@Composable
fun LatencyHistoryCard(sessions: List<LatencySession>, routerColor: Color, netColor: Color) {
    if (sessions.isEmpty()) return
    val recent = sessions.takeLast(15)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Historial de mediciones"), style = MaterialTheme.typography.titleSmall)
            Text(
                tr("Cada vez que sales del monitor guardamos el promedio. Así ves si tu WiFi o tu Internet empeoran a ciertas horas."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (recent.size >= 2) HistoryLines(recent, routerColor, netColor)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("● " + tr("Router"), color = routerColor, style = MaterialTheme.typography.labelMedium)
                Text("● " + tr("Internet"), color = netColor, style = MaterialTheme.typography.labelMedium)
            }
            val fmt = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
            sessions.takeLast(10).reversed().forEachIndexed { i, x ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(fmt.format(java.util.Date(x.at)), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            tr("%1\$s min", (x.seconds / 60).coerceAtLeast(1)) +
                                if (x.routerLoss > 0 || x.internetLoss > 0) " · " + tr("pérdida %1\$s%%", maxOf(x.routerLoss, x.internetLoss)) else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(x.routerAvg?.let { "$it ms" } ?: "—", color = routerColor, style = MaterialTheme.typography.bodyMedium)
                    Text("  ·  ", style = MaterialTheme.typography.bodyMedium)
                    Text(x.internetAvg?.let { "$it ms" } ?: "—", color = netColor, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** Dos líneas (router e Internet) con el promedio de cada medición, de la más vieja a la más nueva. */
@Composable
private fun HistoryLines(list: List<LatencySession>, routerColor: Color, netColor: Color) {
    val max = list.maxOf { maxOf(it.routerAvg ?: 0, it.internetAvg ?: 0) }.coerceAtLeast(10)
    val grid = MaterialTheme.colorScheme.outlineVariant
    Text(tr("Máx. %1\$s ms", max), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val step = if (list.size > 1) size.width / (list.size - 1) else size.width
        drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
        fun line(values: List<Long?>, color: Color, dashed: Boolean) {
            val path = Path()
            var started = false
            values.forEachIndexed { i, v ->
                if (v == null) { started = false; return@forEachIndexed }
                val x = i * step
                val y = size.height - (v.toFloat() / max * size.height)
                if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                drawCircle(color, radius = 3.dp.toPx(), center = Offset(x, y))
            }
            drawPath(
                path, color,
                style = Stroke(
                    width = 2.5.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null,
                ),
            )
        }
        line(list.map { it.routerAvg }, routerColor, dashed = false)
        line(list.map { it.internetAvg }, netColor, dashed = true)
    }
}
