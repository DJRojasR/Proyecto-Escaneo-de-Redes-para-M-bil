package com.xyntra.wifiscanner.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xyntra.wifiscanner.i18n.tr

/**
 * Muestra un mapa (mapa de red, plano o mapa de calor) ocupando toda la pantalla.
 * Arriba va el mapa; abajo, en [bottom], los controles mínimos de esa pantalla.
 * El botón para salir lo pone cada mapa con [FullscreenButton].
 */
@Composable
fun FullscreenMap(
    onClose: () -> Unit,
    bottom: @Composable ColumnScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f).fillMaxWidth(), content = content)
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), content = bottom)
            }
        }
    }
}

/** Botón para entrar o salir de la pantalla completa. */
@Composable
fun FullscreenButton(fullscreen: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(
            if (fullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
            contentDescription = if (fullscreen) tr("Salir de pantalla completa") else tr("Pantalla completa"),
        )
    }
}
