package com.xyntra.wifiscanner.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

/** Botón "Ignorar" de la notificación de batería: no volvemos a avisar. Solo lo llama la propia app. */
class BatteryIgnoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        BatteryGuard.setIgnored(context, true)
        NotificationManagerCompat.from(context).cancel(Notifier.ID_BATTERY)
    }
}
