package com.xyntra.wifiscanner.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.monitor.MonitorScheduler
import com.xyntra.wifiscanner.net.NetworkInfoProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ============================================================ Bienvenida (primer uso)

/**
 * Dos pantallas al abrir la app por primera vez: qué vas a ver (y por qué algunos equipos
 * salen sin nombre) y "¿Te aviso si entra alguien?", que pide el permiso de notificaciones
 * y enciende la Vigilancia. Sin vigilancia la app no tiene motivo para volver a avisarte.
 */
@Composable
fun WelcomeFlow(onDone: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as XyntraApp
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableIntStateOf(0) }

    fun turnOnMonitoring() {
        scope.launch {
            val key = withContext(Dispatchers.IO) { NetworkInfoProvider.current(app)?.takeIf { it.isWifi }?.key }
            val m = app.settings.monitor.value
            // Si ahora no hay WiFi, la red se elige sola la próxima vez que te conectes
            val new = m.copy(autoEnabled = true, notifyIntruders = true, networkKey = m.networkKey ?: key)
            app.settings.setMonitor(new)
            MonitorScheduler.apply(app, new, reschedule = true)
            onDone()
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Con o sin permiso, la vigilancia queda encendida (los avisos se ven en la app)
        turnOnMonitoring()
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AnimatedContent(targetState = page, label = "welcome") { p ->
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (p == 0) {
                    WelcomePage(
                        icon = Icons.Outlined.Devices,
                        title = tr("Mira quién usa tu WiFi"),
                        text = tr("XYNTRA busca todos los equipos conectados a tu red y te explica en palabras sencillas qué es cada uno. Marca como tuyos los que reconozcas."),
                        note = tr("Android no deja ver el nombre de algunos equipos. Si uno sale sin nombre, no es un error: pónselo tú."),
                    )
                    Spacer(Modifier.height(32.dp))
                    Button(onClick = { page = 1 }, modifier = Modifier.fillMaxWidth()) { Text(tr("Siguiente")) }
                } else {
                    WelcomePage(
                        icon = Icons.Outlined.NotificationsActive,
                        title = tr("¿Te aviso si entra alguien?"),
                        text = tr("XYNTRA puede revisar tu red sola cada 30 minutos, aunque no abras la app, y avisarte si se conecta un equipo que no conoces. Es gratis."),
                        note = tr("Una vez por semana también te mandamos un resumen de tu red. Puedes cambiarlo cuando quieras en Vigilancia."),
                    )
                    Spacer(Modifier.height(32.dp))
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                turnOnMonitoring()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr("Sí, avísame")) }
                    TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(tr("Ahora no")) }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(2) { i ->
                        Surface(
                            shape = CircleShape,
                            color = if (i == p) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(8.dp),
                        ) {}
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePage(icon: ImageVector, title: String, text: String, note: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(88.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(44.dp))
        }
    }
    Spacer(Modifier.height(24.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth()) {
        Spacer(Modifier.width(0.dp))
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
    }
}
