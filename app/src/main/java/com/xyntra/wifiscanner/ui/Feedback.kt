package com.xyntra.wifiscanner.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.google.android.play.core.review.ReviewManagerFactory
import com.xyntra.wifiscanner.BuildConfig
import com.xyntra.wifiscanner.i18n.tr

/**
 * Calificación y sugerencias. Pedimos la calificación de Google Play solo después de un
 * momento positivo (una revisión sin desconocidos), a partir del 3.er día, y una sola vez:
 * así no molestamos y llegan opiniones de gente que ya vio la app funcionar.
 */
object Feedback {

    private const val PREFS = "feedback"
    private const val STORE_ID = "com.xyntra.wifiscanner"
    private const val SUPPORT_EMAIL = "josteinrojas590@gmail.com"
    private const val MIN_DAYS_MS = 3L * 24 * 60 * 60 * 1000

    /** Llamar en un momento positivo: puede mostrar la ventanita de calificación de Google. */
    fun onPositiveMoment(context: Context) {
        val activity = context.findActivity() ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean("review_asked", false)) return
        val installedAt = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        }.getOrDefault(System.currentTimeMillis())
        if (System.currentTimeMillis() - installedAt < MIN_DAYS_MS) return
        prefs.edit().putBoolean("review_asked", true).apply()
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful && !activity.isFinishing) {
                manager.launchReviewFlow(activity, task.result)
            }
        }
    }

    /** Abre la ficha de la app en Google Play para calificarla. */
    fun openStore(context: Context) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$STORE_ID"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$STORE_ID"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(market) }.onFailure { runCatching { context.startActivity(web) } }
    }

    /** Abre el correo con la versión y el teléfono ya escritos, para responder mejor. */
    fun sendSuggestion(context: Context) {
        val body = "\n\n—\n" +
            "XYNTRA ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
            "Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}"
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, tr("XYNTRA – Sugerencia"))
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            // Sin app de correo: copiamos la dirección para que la pegue donde quiera
            runCatching {
                val cb = context.getSystemService(android.content.ClipboardManager::class.java)
                cb?.setPrimaryClip(android.content.ClipData.newPlainText("email", SUPPORT_EMAIL))
            }
            android.widget.Toast.makeText(
                context,
                tr("No encontramos una app de correo. Copiamos nuestra dirección: %1\$s", SUPPORT_EMAIL),
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
