package com.xyntra.wifiscanner.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.ui.MainViewModel
import com.xyntra.wifiscanner.ui.ScreenScaffold

// ============================================================ "Encontré un desconocido: ¿y ahora?"

/**
 * Guía para cuando aparece un equipo que nadie reconoce. Un teléfono no puede bloquear
 * equipos de la red (solo el router puede), así que explicamos qué hacer, paso a paso,
 * con el panel del router ya detectado.
 *
 * [deviceId]: el equipo que generó la duda (para el botón "Es mío, me equivoqué"), o null.
 */
@Composable
fun IntruderGuideScreen(
    vm: MainViewModel,
    deviceId: Long?,
    onCheckSecurity: () -> Unit,
    onBack: () -> Unit,
) {
    val s by vm.home.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val gateway = s.network?.gateway
    val device = deviceId?.let { id -> (s.devices + s.oldDevices).firstOrNull { it.id == id } }

    ScreenScaffold(title = tr("Encontré un desconocido"), onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                tr("Tranquilo: casi siempre es un equipo de la casa que no reconociste (una TV, un foco inteligente, la consola o el celular de una visita). Sigue estos pasos en orden."),
                style = MaterialTheme.typography.bodyMedium,
            )
            device?.let {
                Text(
                    tr("Equipo: %1\$s · %2\$s", it.title, it.ip),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            GuideStep(
                1, tr("Asegúrate de que no es tuyo"),
                tr("Pregunta en casa y apaga tus equipos uno por uno (o quítales el WiFi). Luego toca \"Revisar ahora\" en Inicio: si el desconocido desaparece, ya sabes cuál era. Ponle nombre para no volver a dudar."),
            )
            GuideStep(
                2, tr("Cambia la clave de tu WiFi"),
                tr("Es la forma segura de sacar a quien no debe estar: al cambiarla, todos los equipos se desconectan y solo vuelven los que tienen la clave nueva. Usa una clave larga (12 caracteres o más) y elige WPA2 o WPA3."),
            ) {
                if (gateway != null) {
                    Button(onClick = { runCatching { uri.openUri("http://$gateway") } }) {
                        Text(tr("Abrir el panel de mi router"))
                    }
                    Text(
                        tr("El usuario y la clave del panel suelen estar en la etiqueta de abajo del router. La opción se llama \"WiFi\", \"Wireless\" o \"WLAN\"."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            GuideStep(
                3, tr("Apaga el WPS"),
                tr("El WPS (el botón para conectar sin clave) es la puerta más fácil para entrar a una red ajena. En el mismo panel del router, busca \"WPS\" y desactívalo."),
            )
            GuideStep(
                4, tr("Si quieres, bloquéalo en el router"),
                tr("Muchos routers tienen \"Control de acceso\" o \"Filtro MAC\" en la lista de equipos conectados: desde ahí puedes bloquear uno concreto. XYNTRA no puede hacerlo desde el teléfono: solo el router puede sacar un equipo de tu red."),
            )

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Revisa también tu router"), style = MaterialTheme.typography.titleSmall)
                    Text(
                        tr("La Revisión de tu red comprueba si tu router tiene puertas abiertas, como el WPS o un panel sin protección."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = onCheckSecurity) { Text(tr("Revisar mi red")) }
                }
            }

            if (device?.id != null && !device.trusted) {
                OutlinedButton(
                    onClick = { vm.trust(device.id); onBack() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(tr("Era mío, me equivoqué")) }
            }
        }
    }
}

@Composable
private fun GuideStep(number: Int, title: String, text: String, extra: (@Composable () -> Unit)? = null) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(14.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(28.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "$number",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodySmall)
                extra?.invoke()
            }
        }
    }
}
