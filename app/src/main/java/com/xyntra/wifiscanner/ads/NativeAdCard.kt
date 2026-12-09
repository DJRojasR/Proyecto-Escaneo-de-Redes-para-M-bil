package com.xyntra.wifiscanner.ads

import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.xyntra.wifiscanner.BuildConfig
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.i18n.tr

/**
 * Anuncio nativo: una tarjeta con el mismo estilo de la app, debajo de un resultado
 * (velocidad medida, Revisión de tu red). No interrumpe como uno de pantalla completa.
 *
 * Solo aparece en la versión gratis, con el consentimiento ya resuelto y si hay un bloque
 * de anuncios nativo configurado. Si no carga, no ocupa espacio.
 */
@Composable
fun NativeAdCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as XyntraApp
    val ready by app.ads.ready.collectAsStateWithLifecycle()
    val premium by app.premium.state.collectAsStateWithLifecycle()
    if (!ready || premium.isPremium || BuildConfig.NATIVE_AD_UNIT.isBlank()) return

    var ad by remember { mutableStateOf<NativeAd?>(null) }
    DisposableEffect(Unit) {
        var disposed = false
        val loader = AdLoader.Builder(context, BuildConfig.NATIVE_AD_UNIT)
            .forNativeAd { loaded ->
                if (disposed) loaded.destroy() else ad = loaded
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) = Unit
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .build()
            )
            .build()
        loader.loadAd(AdRequest.Builder().build())
        onDispose {
            disposed = true
            ad?.destroy()
        }
    }

    val current = ad ?: return
    val cs = MaterialTheme.colorScheme
    val onSurface = cs.onSurface.toArgb()
    val muted = cs.onSurfaceVariant.toArgb()
    val primary = cs.primary.toArgb()
    val onPrimary = cs.onPrimary.toArgb()
    val badgeBg = cs.secondaryContainer.toArgb()
    val badgeFg = cs.onSecondaryContainer.toArgb()
    val adLabel = tr("Anuncio")

    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()
                val adView = NativeAdView(ctx)
                val root = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }
                // Fila superior: ícono + etiqueta "Anuncio" + título
                val top = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val icon = ImageView(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                val texts = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val badge = TextView(ctx).apply {
                    text = adLabel
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    setTextColor(badgeFg)
                    setPadding(dp(6), dp(1), dp(6), dp(1))
                    background = GradientDrawable().apply { cornerRadius = dp(4).toFloat(); setColor(badgeBg) }
                }
                val headline = TextView(ctx).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextColor(onSurface)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                texts.addView(badge, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
                texts.addView(headline)
                top.addView(icon)
                top.addView(texts)
                val body = TextView(ctx).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTextColor(muted)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(8), 0, dp(8))
                }
                val media = MediaView(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(160))
                }
                val cta = Button(ctx).apply {
                    isAllCaps = false
                    setTextColor(onPrimary)
                    backgroundTintList = ColorStateList.valueOf(primary)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = dp(8) }
                }
                root.addView(top)
                root.addView(body)
                root.addView(media)
                root.addView(cta)
                adView.addView(root)
                adView.iconView = icon
                adView.headlineView = headline
                adView.bodyView = body
                adView.mediaView = media
                adView.callToActionView = cta
                adView
            },
            update = { adView ->
                (adView.headlineView as TextView).text = current.headline
                (adView.bodyView as TextView).apply {
                    text = current.body
                    visibility = if (current.body.isNullOrBlank()) View.GONE else View.VISIBLE
                }
                (adView.iconView as ImageView).apply {
                    setImageDrawable(current.icon?.drawable)
                    visibility = if (current.icon == null) View.GONE else View.VISIBLE
                }
                adView.mediaView?.apply {
                    mediaContent = current.mediaContent
                    visibility = if (current.mediaContent == null) View.GONE else View.VISIBLE
                }
                (adView.callToActionView as Button).apply {
                    text = current.callToAction
                    visibility = if (current.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
                }
                adView.setNativeAd(current)
            },
        )
    }
}
