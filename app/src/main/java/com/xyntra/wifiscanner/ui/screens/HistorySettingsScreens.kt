package com.xyntra.wifiscanner.ui.screens

import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.data.DarkMode
import com.xyntra.wifiscanner.ui.ScanMembers
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.RadioButton
import androidx.compose.material.icons.outlined.Language
import com.xyntra.wifiscanner.i18n.I18n
import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xyntra.wifiscanner.BuildConfig
import com.xyntra.wifiscanner.ads.AdPolicy
import com.xyntra.wifiscanner.ads.AdsManager
import com.xyntra.wifiscanner.data.AppSettings
import com.xyntra.wifiscanner.data.ThemeColor
import com.xyntra.wifiscanner.premium.PremiumManager
import com.xyntra.wifiscanner.premium.PremiumSource
import com.xyntra.wifiscanner.ui.components.PremiumGold
import com.xyntra.wifiscanner.ui.components.PremiumTag
import com.xyntra.wifiscanner.ui.theme.swatch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.School
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.xyntra.wifiscanner.data.EventType
import com.xyntra.wifiscanner.data.ScanSource
import com.xyntra.wifiscanner.ui.components.LockedCard
import com.xyntra.wifiscanner.ui.components.rememberIsPremium
import com.xyntra.wifiscanner.ui.MainViewModel
import com.xyntra.wifiscanner.ui.ScreenScaffold
import com.xyntra.wifiscanner.ui.components.EmptyState
import com.xyntra.wifiscanner.ui.components.SectionTitle
import com.xyntra.wifiscanner.ui.components.dateTime
import com.xyntra.wifiscanner.ui.components.relativeTime
import com.xyntra.wifiscanner.ui.theme.StatusColors

// ============================================================== Historial

private fun EventType.icon(): ImageVector = when (this) {
    EventType.NEW -> Icons.Outlined.AddCircleOutline
    EventType.BACK -> Icons.AutoMirrored.Outlined.Login
    EventType.LEFT -> Icons.AutoMirrored.Outlined.Logout
    EventType.IP_CHANGED -> Icons.Outlined.SwapHoriz
}

@Composable
fun HistoryScreen(vm: MainViewModel, onOpenDevice: (Long) -> Unit) {
    val home by vm.home.collectAsStateWithLifecycle()
    val h by vm.history.collectAsStateWithLifecycle()
    val isPremium = rememberIsPremium()
    LaunchedEffect(home.network?.key, home.lastScan?.id, isPremium) { vm.loadHistory() }
    var tab by rememberSaveable { mutableStateOf(0) }
    // Días abiertos/cerrados (clave: inicio del día; negativo para la pestaña de escaneos)
    val openDays = remember { androidx.compose.runtime.mutableStateMapOf<Long, Boolean>() }
    val showAll = remember { androidx.compose.runtime.mutableStateMapOf<Long, Boolean>() }

    ScreenScaffold(title = tr("Historial")) { padding ->
        if (h.events.isEmpty() && h.scans.isEmpty()) {
            EmptyState(
                Icons.Outlined.History,
                tr("Todavía no hay historial"),
                tr("Cada vez que escanees, guardaremos qué dispositivos aparecieron, se fueron, volvieron o cambiaron de IP."),
                Modifier.padding(padding),
            )
            return@ScreenScaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (h.hiddenEvents > 0 || h.hiddenScans > 0) {
                item {
                    LockedCard(
                        title = tr("Historial de más de %1\$s días", AppSettings.FREE_HISTORY_DAYS),
                        text = tr("Tienes %1\$s cambios y %2\$s escaneos más antiguos guardados. Con Premium ves todo el historial y la línea de tiempo de cada equipo.", h.hiddenEvents, h.hiddenScans),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            // ---------- Dos pestañas para que no sea una sola lista larga
            item(key = "tabs") {
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        label = { Text(tr("Cambios · %1\$s", h.events.size)) },
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        label = { Text(tr("Escaneos · %1\$s", h.scans.size)) },
                    )
                }
            }

            if (tab == 0) {
                if (h.events.isEmpty()) {
                    item {
                        Text(
                            tr("Aún no hay cambios. Después del primer escaneo, aquí verás cuándo un equipo aparece, se va o cambia de IP."),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
                // Agrupados por día; solo el día más reciente viene abierto
                val days = h.events.groupBy { dayStart(it.first.at) }.toList()
                days.forEachIndexed { index, (day, list) ->
                    val open = openDays[day] ?: (index == 0)
                    item(key = "eh$day") {
                        DayHeader(dayLabel(day), tr("%1\$s cambios", list.size), open) { openDays[day] = !open }
                    }
                    if (open) {
                        val all = showAll[day] == true
                        val shown = if (all) list else list.take(DAY_PREVIEW)
                        items(shown, key = { "e" + it.first.id }) { (e, name) -> EventRow(e, name, onOpenDevice) }
                        if (!all && list.size > DAY_PREVIEW) {
                            item(key = "em$day") {
                                TextButton(onClick = { showAll[day] = true }) {
                                    Text(tr("Ver %1\$s más", list.size - DAY_PREVIEW))
                                }
                            }
                        }
                    }
                }
            } else {
                val days = h.scans.groupBy { dayStart(it.startedAt) }.toList()
                days.forEachIndexed { index, (day, list) ->
                    val open = openDays[-day] ?: (index == 0)
                    item(key = "sh$day") {
                        DayHeader(dayLabel(day), tr("%1\$s escaneos", list.size), open) { openDays[-day] = !open }
                    }
                    if (open) {
                        val all = showAll[-day] == true
                        val shown = if (all) list else list.take(DAY_PREVIEW)
                        items(shown, key = { "s" + it.id }) { sc ->
                            ListItem(
                                modifier = Modifier.clickable { vm.openScan(sc.id, sc.found, sc.startedAt) },
                                headlineContent = { Text(tr("%1\$s dispositivos", sc.found) + if (sc.newCount > 0) tr(" · %1\$s nuevos", sc.newCount) else "") },
                                supportingContent = {
                                    Text(
                                        tr("%1\$s · %2\$s s · %3\$s", dateTime(sc.startedAt), (sc.durationMs + 500) / 1000, sc.subnet) +
                                            if (sc.source != ScanSource.MANUAL) " · ${sc.source.label}" else "",
                                    )
                                },
                                trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                        if (!all && list.size > DAY_PREVIEW) {
                            item(key = "sm$day") {
                                TextButton(onClick = { showAll[-day] = true }) {
                                    Text(tr("Ver %1\$s más", list.size - DAY_PREVIEW))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val members by vm.scanMembers.collectAsStateWithLifecycle()
    members?.let { m ->
        ScanDevicesDialog(m, onOpenDevice = { vm.closeScan(); onOpenDevice(it) }, onDismiss = vm::closeScan)
    }
}

/** Diálogo con los equipos que estaban conectados en un escaneo concreto. */
@Composable
private fun ScanDevicesDialog(m: ScanMembers, onOpenDevice: (Long) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(tr("Foto de tu red"))
            }
        },
        text = {
            if (m.devices.isEmpty()) {
                Text(tr("No guardamos qué equipos había en este escaneo (es anterior a esta función)."))
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    // Encabezado claramente histórico: fecha y hora del escaneo, no la red actual
                    Text(dateTime(m.at), style = MaterialTheme.typography.titleSmall)
                    Text(
                        tr("Así estaba tu red: %1\$s equipos conectados. Toca uno para ver su detalle.", m.devices.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                    )
                    m.devices.forEach { (d, ip) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenDevice(d.id) }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(9.dp).clip(CircleShape).background(StatusColors.good))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.displayName, style = MaterialTheme.typography.bodyMedium)
                                Text(ip, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
}

// ============================================================== Ajustes

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    ads: AdsManager,
    premium: PremiumManager,
    settings: AppSettings,
    activity: Activity?,
    onPremium: () -> Unit,
    onMonitor: () -> Unit,
    onLearn: () -> Unit,
    onBack: () -> Unit,
) {
    val uri = LocalUriHandler.current
    var confirmClear by remember { mutableStateOf(false) }
    var choosingLanguage by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val p by premium.state.collectAsStateWithLifecycle()
    val appearance by settings.appearance.collectAsStateWithLifecycle()

    ScreenScaffold(title = tr("Ajustes"), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {

            // ---------------------------------------------------------------- Tu cuenta
            SectionTitle(tr("Tu cuenta"), Modifier.padding(horizontal = 16.dp))
            ListItem(
                modifier = Modifier.clickable(onClick = onPremium),
                headlineContent = { Text(if (p.isPremium) tr("Tienes XYNTRA Premium") else tr("Hazte Premium")) },
                supportingContent = {
                    Text(
                        when (p.source) {
                            PremiumSource.LIFETIME -> tr("Pago único: Premium para siempre.")
                            PremiumSource.SUBSCRIPTION -> tr("Suscripción Premium activa. Toca para administrarla.")
                            PremiumSource.REVIEW -> tr("Acceso de revisión temporal.")
                            null -> tr("Sin anuncios, mapa de red, plano de tu casa y más.")
                        },
                    )
                },
                leadingContent = { Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = PremiumGold) },
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // ---------------------------------------------------------------- General
            SectionTitle(tr("General"), Modifier.padding(horizontal = 16.dp))
            // Opción escondida: solo aparece si alguna vez tocaste "Ignorar" en el aviso de batería
            var batteryIgnored by remember { mutableStateOf(com.xyntra.wifiscanner.monitor.BatteryGuard.isIgnored(context)) }
            if (batteryIgnored) {
                ListItem(
                    modifier = Modifier.clickable {
                        com.xyntra.wifiscanner.monitor.BatteryGuard.setIgnored(context, false)
                        batteryIgnored = false
                    },
                    headlineContent = { Text(tr("Volver a avisarme de la batería")) },
                    supportingContent = { Text(tr("Ignoraste el aviso de que el ahorro de batería frena la vigilancia. Tócalo para que te vuelva a avisar si pasa.")) },
                )
            }
            val languageChoice = remember { I18n.selected(context) }
            ListItem(
                modifier = Modifier.clickable { choosingLanguage = true },
                headlineContent = { Text(tr("Idioma")) },
                supportingContent = {
                    Text(
                        if (languageChoice == I18n.AUTO) tr("Automático (idioma del teléfono)") + " · " + I18n.nameOf(I18n.current)
                        else I18n.nameOf(languageChoice),
                    )
                },
                leadingContent = { Icon(Icons.Outlined.Language, contentDescription = null) },
            )
            ListItem(
                modifier = Modifier.clickable(onClick = onMonitor),
                headlineContent = { Text(tr("Vigilancia de la red")) },
                supportingContent = { Text(tr("Escaneos automáticos y alerta de intrusos.")) },
                leadingContent = { Icon(Icons.Outlined.Shield, contentDescription = null) },
            )
            ListItem(
                headlineContent = { Text(tr("Apariencia")) },
                supportingContent = { Text(tr("Modo claro u oscuro y color de la app.")) },
                leadingContent = { Icon(Icons.Outlined.Palette, contentDescription = null) },
            )
            Row(
                Modifier.padding(start = 56.dp, end = 16.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DarkMode.entries.forEach { mode ->
                    FilterChip(
                        selected = appearance.dark == mode,
                        onClick = { settings.setAppearance(appearance.copy(dark = mode)) },
                        label = { Text(mode.label) },
                    )
                }
            }
            Row(
                Modifier
                    .padding(start = 56.dp, top = 8.dp, bottom = 4.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ThemeColor.entries.forEach { c ->
                    val selected = appearance.color == c
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(c.swatch())
                            .then(
                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { settings.setAppearance(appearance.copy(color = c)) },
                    )
                }
            }
            Text(
                appearance.color.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 56.dp, bottom = 8.dp),
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // ---------------------------------------------------------------- Ayuda
            SectionTitle(tr("Ayuda"), Modifier.padding(horizontal = 16.dp))
            ListItem(
                modifier = Modifier.clickable(onClick = onLearn),
                headlineContent = { Text(tr("¿Qué estoy viendo?")) },
                supportingContent = { Text(tr("Explicaciones sencillas de IP, router, puertos, latencia y más.")) },
                leadingContent = { Icon(Icons.Outlined.School, contentDescription = null) },
            )
            ListItem(
                modifier = Modifier.clickable { com.xyntra.wifiscanner.ui.Feedback.sendSuggestion(context) },
                headlineContent = { Text(tr("Enviar una sugerencia")) },
                supportingContent = { Text(tr("¿Algo no funciona o se te ocurre una mejora? Escríbenos: leemos todo.")) },
                leadingContent = { Icon(Icons.Outlined.MailOutline, contentDescription = null) },
            )
            ListItem(
                modifier = Modifier.clickable { com.xyntra.wifiscanner.ui.Feedback.openStore(context) },
                headlineContent = { Text(tr("Calificar XYNTRA")) },
                supportingContent = { Text(tr("Si te gusta la app, tu opinión en Google Play nos ayuda mucho.")) },
                leadingContent = { Icon(Icons.Outlined.StarOutline, contentDescription = null) },
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // ---------------------------------------------------------------- Privacidad
            // Google Play exige el enlace a la política de privacidad dentro de la app, y las
            // opciones de anuncios (solo aparecen en Europa/Reino Unido, donde la ley las pide).
            SectionTitle(tr("Privacidad"), Modifier.padding(horizontal = 16.dp))
            ListItem(
                headlineContent = { Text(tr("Tus datos se quedan en tu teléfono")) },
                supportingContent = {
                    Text(
                        tr("Los dispositivos, nombres e historial se guardan solo en este teléfono. La app no envía la información de tu red a ningún servidor."),
                    )
                },
                leadingContent = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            )
            ListItem(
                modifier = Modifier.clickable { runCatching { uri.openUri(BuildConfig.PRIVACY_POLICY_URL) } },
                headlineContent = { Text(tr("Política de privacidad")) },
                supportingContent = { Text(tr("Abre la política completa en el navegador.")) },
                leadingContent = { Icon(Icons.Outlined.Policy, contentDescription = null) },
            )
            if (ads.privacyOptionsRequired && activity != null) {
                ListItem(
                    modifier = Modifier.clickable { ads.showPrivacyOptions(activity) },
                    headlineContent = { Text(tr("Opciones de privacidad de anuncios")) },
                    supportingContent = { Text(tr("Cambia tu consentimiento para anuncios personalizados.")) },
                    leadingContent = { Icon(Icons.Outlined.ManageAccounts, contentDescription = null) },
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // ---------------------------------------------------------------- Datos
            SectionTitle(tr("Datos"), Modifier.padding(horizontal = 16.dp))
            ListItem(
                modifier = Modifier.clickable { vm.trustAll() },
                headlineContent = { Text(tr("Marcar todos los dispositivos como conocidos")) },
                supportingContent = { Text(tr("Útil después de revisar tu red por primera vez.")) },
                leadingContent = { Icon(Icons.Outlined.DoneAll, contentDescription = null) },
            )
            ListItem(
                modifier = Modifier.clickable { confirmClear = true },
                headlineContent = { Text(tr("Borrar todos los datos"), color = MaterialTheme.colorScheme.error) },
                supportingContent = { Text(tr("Elimina dispositivos, nombres personalizados e historial.")) },
                leadingContent = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // ---------------------------------------------------------------- Acerca de
            SectionTitle(tr("Acerca de"), Modifier.padding(horizontal = 16.dp))
            ListItem(
                headlineContent = { Text(tr("XYNTRA %1\$s", BuildConfig.VERSION_NAME)) },
                supportingContent = {
                    Text(tr("Escanea solo redes en las que tengas permiso: tu casa o una red que administres."))
                },
                leadingContent = { Icon(Icons.Outlined.Info, contentDescription = null) },
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (choosingLanguage) {
        val current = remember { I18n.selected(context) }
        AlertDialog(
            onDismissRequest = { choosingLanguage = false },
            title = { Text(tr("Idioma")) },
            text = {
                Column {
                    Text(
                        tr("La app se reiniciará para aplicar el idioma."),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        item {
                            LanguageRow(
                                tr("Automático (idioma del teléfono)"),
                                current == I18n.AUTO,
                            ) {
                                choosingLanguage = false
                                if (current != I18n.AUTO) activity?.let { I18n.selectAndRestart(it, I18n.AUTO) }
                            }
                        }
                        items(I18n.languages) { lang ->
                            LanguageRow(lang.nativeName, current == lang.code) {
                                choosingLanguage = false
                                if (current != lang.code) activity?.let { I18n.selectAndRestart(it, lang.code) }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingLanguage = false }) { Text(tr("Cancelar")) } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("¿Borrar todos los datos?")) },
            text = { Text(tr("Se eliminarán los dispositivos guardados, sus nombres personalizados y todo el historial. No se puede deshacer.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearAllData()
                }) { Text(tr("Borrar")) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(tr("Cancelar")) } },
        )
    }
}


@Composable
private fun LanguageRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** En cada día se muestran estos primeros; el resto con "Ver más". */
private const val DAY_PREVIEW = 8

private fun dayStart(at: Long): Long = java.util.Calendar.getInstance().apply {
    timeInMillis = at
    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
}.timeInMillis

/** "Hoy", "Ayer" o "lun 07/12". */
private fun dayLabel(day: Long): String {
    val today = dayStart(System.currentTimeMillis())
    return when (day) {
        today -> tr("Hoy")
        today - 24L * 60 * 60 * 1000 -> tr("Ayer")
        else -> java.text.SimpleDateFormat("EEE dd/MM", java.util.Locale.getDefault()).format(java.util.Date(day))
    }
}

/** Cabecera de un día: se toca para abrirlo o cerrarlo. */
@Composable
private fun DayHeader(label: String, count: String, open: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(count, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Icon(
            if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

/** Una fila de "Cambios en tu red". */
@Composable
private fun EventRow(e: com.xyntra.wifiscanner.data.DeviceEvent, name: String, onOpenDevice: (Long) -> Unit) {
    val color = when (e.type) {
        EventType.NEW -> StatusColors.warn
        EventType.BACK -> StatusColors.good
        EventType.LEFT -> StatusColors.idle
        EventType.IP_CHANGED -> MaterialTheme.colorScheme.tertiary
    }
    Row(
        Modifier.fillMaxWidth().clickable { onOpenDevice(e.deviceId) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(e.type.icon(), contentDescription = null, tint = color)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(
                e.type.label + " · " + (if (e.detail != null) "${e.detail} → ${e.ip}" else e.ip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(relativeTime(e.at), style = MaterialTheme.typography.labelSmall)
    }
}
