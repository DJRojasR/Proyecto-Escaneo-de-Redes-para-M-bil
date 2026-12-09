package com.xyntra.wifiscanner.ui.components

import com.xyntra.wifiscanner.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xyntra.wifiscanner.XyntraApp

/** Abre la pantalla Premium desde cualquier lugar (lo define XyntraRoot). */
val LocalOpenPremium = staticCompositionLocalOf<() -> Unit> { {} }

/** Color dorado de las etiquetas Premium. */
val PremiumGold = Color(0xFFB7791F)

/**
 * true dentro de una herramienta Premium a la que un usuario gratis entró viendo un anuncio.
 * Lo pone [PremiumToolEntry]; dura mientras la herramienta esté abierta.
 */
val LocalPremiumToolPass = staticCompositionLocalOf { false }

/**
 * true si el usuario tiene Premium (se actualiza solo al comprar o vencer), o si está dentro de
 * una herramienta Premium a la que entró con un anuncio.
 */
@Composable
fun rememberIsPremium(): Boolean {
    val app = LocalContext.current.applicationContext as XyntraApp
    val state by app.premium.state.collectAsStateWithLifecycle()
    return state.isPremium || LocalPremiumToolPass.current
}

/**
 * true SOLO si el usuario pagó Premium. Las funciones "Pro" (foto del plano, mapa en vivo,
 * aviso de caída de Internet…) usan esto: no se desbloquean viendo un video.
 */
@Composable
fun rememberIsRealPremium(): Boolean {
    val app = LocalContext.current.applicationContext as XyntraApp
    val state by app.premium.state.collectAsStateWithLifecycle()
    return state.isPremium
}

/** Etiqueta "Pro" con candado, para las funciones que solo trae Premium. */
@Composable
fun ProTag(modifier: Modifier = Modifier) {
    Tag(tr("Pro"), PremiumGold, modifier, icon = Icons.Outlined.Lock)
}

/**
 * Aviso al tocar una función Pro sin Premium. Es una pequeña "vitrina": la función que quiso
 * usar, lo demás que trae Premium, el precio y un botón dorado para verlo.
 */
@Composable
fun ProFeatureDialog(title: String, text: String, onDismiss: () -> Unit) {
    val openPremium = LocalOpenPremium.current
    val app = LocalContext.current.applicationContext as XyntraApp
    val plans by app.premium.state.collectAsStateWithLifecycle()
    val navy = Color(0xFF04165A)
    val gold = Color(0xFFE0A93B)
    val goldDark = PremiumGold

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column {
                // ---------- Cabecera azul con la medalla dorada
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(navy, Color(0xFF0B2C8C)),
                            ),
                        )
                        .padding(top = 24.dp, bottom = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        androidx.compose.material3.Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = gold.copy(alpha = 0.18f),
                            modifier = Modifier.size(72.dp),
                        ) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.WorkspacePremium,
                                    contentDescription = null,
                                    tint = gold,
                                    modifier = Modifier.size(40.dp),
                                )
                            }
                        }
                        Spacer(Modifier.size(10.dp))
                        Text(
                            "XYNTRA PREMIUM",
                            color = gold,
                            style = MaterialTheme.typography.labelLarge,
                            letterSpacing = 2.sp,
                        )
                    }
                }

                Column(
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    // ---------- Lo demás que trae
                    Text(
                        tr("Con Premium también tienes:"),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    listOf(
                        tr("Sin anuncios"),
                        tr("Mapa de red en vivo"),
                        tr("Aviso si se cae tu Internet o un AP"),
                        tr("Plano de tu casa y mapa de calor WiFi"),
                    ).forEach { benefit ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = goldDark,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(benefit, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    // ---------- Precio (cuando Google Play ya lo dio)
                    val price = plans.yearly?.price ?: plans.monthly?.price
                    if (price != null) {
                        Text(
                            tr("Desde %1\$s · cancela cuando quieras", price),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    // ---------- Botón dorado
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
                            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(goldDark, gold)))
                            .clickable { onDismiss(); openPremium() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tr("Desbloquear Premium"),
                            color = Color(0xFF1B1200),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    androidx.compose.material3.TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr("Ahora no")) }
                }
            }
        }
    }
}

/**
 * Envuelve la pantalla de una herramienta Premium. Si se entró por el anuncio (o en los 10 minutos
 * libres), la herramienta queda abierta mientras se use, aunque el tiempo libre se acabe.
 * Si alguien llega sin pasar por ahí, ve la vista previa bloqueada como siempre.
 */
@Composable
fun PremiumToolEntry(content: @Composable () -> Unit) {
    val app = LocalContext.current.applicationContext as XyntraApp
    val allowed = rememberSaveable { app.ads.consumePremiumEntry() || app.ads.premiumPassActive() }
    CompositionLocalProvider(LocalPremiumToolPass provides allowed) { content() }
}

/** Etiqueta pequeña "Premium" junto a un título. */
@Composable
fun PremiumTag(modifier: Modifier = Modifier) {
    Tag(tr("Premium"), PremiumGold, modifier)
}

/**
 * Vista previa de una función Premium bloqueada (RF-23): dice qué hace y ofrece
 * desbloquearla, sin interrumpir el uso gratis.
 */
@Composable
fun LockedCard(title: String, text: String, modifier: Modifier = Modifier) {
    val openPremium = LocalOpenPremium.current
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                PremiumTag()
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = openPremium) {
                Icon(Icons.Outlined.WorkspacePremium, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(tr("Ver Premium"))
            }
        }
    }
}

/** Muestra [content] si el usuario es Premium; si no, la vista previa bloqueada. */
@Composable
fun PremiumGate(title: String, text: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (rememberIsPremium()) content() else LockedCard(title, text, modifier)
}
