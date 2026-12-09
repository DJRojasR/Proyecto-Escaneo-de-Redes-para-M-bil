package com.xyntra.wifiscanner.premium

import com.xyntra.wifiscanner.i18n.tr
import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.xyntra.wifiscanner.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * De dónde viene el Premium del usuario. [REVIEW] es el acceso temporal que se activa con
 * el código de revisión que solo conocen los revisores de Google Play (ver [PremiumManager.redeemReviewCode]).
 */
enum class PremiumSource { SUBSCRIPTION, LIFETIME, REVIEW }

/** Un plan que se muestra en la pantalla Premium, con el precio que da Google Play. */
data class PlanInfo(
    val productId: String,
    val price: String,
    /** "Prueba gratis de 7 días" u otro detalle; null si no aplica. */
    val trial: String?,
    /** Solo el anual: "Ahorras 58 %" frente a pagar 12 meses. */
    val saving: String? = null,
)

data class PremiumState(
    val isPremium: Boolean = false,
    val source: PremiumSource? = null,
    /** true cuando ya hablamos con Google Play y tenemos los precios. */
    val storeReady: Boolean = false,
    val monthly: PlanInfo? = null,
    val yearly: PlanInfo? = null,
    val pendingPayment: Boolean = false,
    val message: String? = null,
    /** Hasta cuándo dura el acceso de revisión (0 si no hay). */
    val reviewUntil: Long = 0L,
    /** Tiene Premium pero eligió ver la app como un usuario gratis (con anuncios y candados). */
    val simulatingFree: Boolean = false,
)

/**
 * Compras de XYNTRA Premium con Google Play Billing (RF-20, RF-21).
 *
 * Producto que debes crear en Play Console con estos mismos IDs:
 *  - Suscripción [SUB_ID] con dos planes base:
 *     · [BASE_PLAN_MONTHLY]: US$ 2 al mes, renovación automática.
 *     · [BASE_PLAN_YEARLY]: US$ 10 al año, renovación automática.
 *    Google Play los convierte a la moneda de cada país. Sin prueba gratis (si algún día se
 *    crea una oferta de prueba, la app la muestra sola).
 *  - Ya no hay pago "de por vida". [LIFETIME] y [SUB_MONTHLY_OLD] solo se reconocen por si
 *    alguien los hubiera comprado en una prueba anterior.
 *
 * El estado Premium se guarda en el teléfono para que funcione sin Internet y se
 * vuelve a comprobar con Google Play cada vez que se abre la app, así el usuario
 * lo recupera al reinstalar o al cambiar de celular con la misma cuenta.
 *
 * Nota de seguridad: la verificación de la compra es solo local (contra la respuesta
 * de la Billing Library), sin un servidor propio que valide la firma de la compra.
 * Es una decisión de producto consciente: esta app no tiene backend, y el riesgo de
 * no verificar server-side es de negocio (alguien podría intentar forzar el estado
 * Premium en su propio teléfono), nunca de exposición de datos de otros usuarios.
 * Premium solo se activa con una compra real de Google Play: no hay ningún modo de
 * "simular" la compra. Para probar sin pagar, usa las cuentas de prueba de licencias de
 * Play Console (ver docs/PREMIUM.md).
 */
class PremiumManager(context: Context) : PurchasesUpdatedListener {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("premium", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<PremiumState> = _state.asStateFlow()

    private val _celebrate = MutableStateFlow<PremiumSource?>(null)

    /**
     * Plan recién confirmado por Google Play, para mostrar la animación de "Pago confirmado".
     * Solo se activa con una compra nueva (o un pago pendiente que se aprueba), nunca al
     * abrir la app ni al restaurar compras. La pantalla lo descarta con [celebrationShown].
     */
    val celebrate: StateFlow<PremiumSource?> = _celebrate.asStateFlow()

    fun celebrationShown() {
        _celebrate.value = null
    }

    val isPremium: Boolean get() = _state.value.isPremium

    /** "Ver la app sin Premium": no quita la compra, solo muestra la versión gratis. */
    private val simulatingFree: Boolean get() = prefs.getBoolean(KEY_SIMULATE_FREE, false)

    fun setSimulateFree(on: Boolean) {
        prefs.edit().putBoolean(KEY_SIMULATE_FREE, on).apply()
        _state.update { it.copy(isPremium = it.source != null && !on, simulatingFree = on) }
    }

    /** La suscripción Premium, con sus dos planes base (mensual y anual). */
    private var subDetails: ProductDetails? = null

    private val client: BillingClient = BillingClient.newBuilder(app)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    // ------------------------------------------------------------------ conexión

    @Volatile
    private var connecting = false

    /** true mientras el usuario espera la respuesta de "Restaurar compras". */
    @Volatile
    private var restoring = false

    fun start() {
        if (client.isReady) {
            refresh()
            return
        }
        if (connecting) return
        connecting = true
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                if (result.responseCode == BillingResponseCode.OK) {
                    refresh()
                } else {
                    Log.i(TAG, "Google Play Billing no disponible: ${result.debugMessage}")
                    if (restoring) restoreFailed()
                }
            }

            override fun onBillingServiceDisconnected() {
                connecting = false
                // enableAutoServiceReconnection() vuelve a conectar solo en la próxima llamada.
            }
        })
    }

    /** Vuelve a pedir precios y compras a Google Play (RF-21: restaurar compras). */
    fun refresh() {
        if (!client.isReady) {
            start()
            return
        }
        queryProducts()
        queryPurchases()
    }

    /**
     * "Restaurar compras": para quien ya pagó y cambió de celular o reinstaló la app.
     * Pregunta a Google Play por las compras de esta cuenta y siempre responde con un mensaje.
     */
    fun restore() {
        restoring = true
        refresh()
    }

    private fun restoreFailed() {
        restoring = false
        _state.update {
            it.copy(message = tr("Aún no podemos conectar con Google Play. Revisa tu Internet e inténtalo de nuevo."))
        }
    }

    private fun queryProducts() {
        val subs = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(SUB_ID).setProductType(ProductType.SUBS).build()
            )
        ).build()
        client.queryProductDetailsAsync(subs) { result, details ->
            if (result.responseCode == BillingResponseCode.OK) {
                subDetails = details.productDetailsList.firstOrNull { it.productId == SUB_ID }
                publishPlans()
            }
        }
    }

    private fun publishPlans() {
        val pd = subDetails
        fun plan(basePlan: String, priceText: String): Pair<PlanInfo, Long>? {
            val details = pd ?: return null
            val offer = pickSubscriptionOffer(details, basePlan) ?: return null
            val phases = offer.pricingPhases.pricingPhaseList
            val recurring = phases.lastOrNull() ?: return null
            val trialPhase = phases.firstOrNull { it.priceAmountMicros == 0L }
            return PlanInfo(
                productId = details.productId,
                price = tr(priceText, recurring.formattedPrice),
                trial = trialPhase?.let { tr("Prueba gratis de %1\$s", periodText(it.billingPeriod)) },
            ) to recurring.priceAmountMicros
        }
        val monthly = plan(BASE_PLAN_MONTHLY, "%1\$s al mes")
        val yearly = plan(BASE_PLAN_YEARLY, "%1\$s al año")
        // Cuánto ahorra el anual frente a pagar 12 meses
        val saving = if (monthly != null && yearly != null && monthly.second > 0) {
            val pct = (100 - yearly.second * 100 / (monthly.second * 12)).toInt()
            if (pct > 0) tr("Ahorras %1\$s", "$pct %") else null
        } else null
        _state.update {
            it.copy(storeReady = true, monthly = monthly?.first, yearly = yearly?.first?.copy(saving = saving))
        }
    }

    private fun queryPurchases() {
        val all = ArrayList<Purchase>()
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(ProductType.SUBS).build()
        ) { subsResult, subs ->
            if (subsResult.responseCode != BillingResponseCode.OK) {
                if (restoring) restoreFailed()
                return@queryPurchasesAsync
            }
            all += subs
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()
            ) { inappResult, inapp ->
                if (inappResult.responseCode != BillingResponseCode.OK) {
                    if (restoring) restoreFailed()
                    return@queryPurchasesAsync
                }
                all += inapp
                applyPurchases(all, fromQuery = true)
            }
        }
    }

    // ------------------------------------------------------------------ compra

    /** Abre la hoja de pago de Google Play. [yearly] = plan anual; si no, el mensual. */
    fun buy(activity: Activity, yearly: Boolean) {
        val pd = subDetails
        val offer = pd?.let { pickSubscriptionOffer(it, if (yearly) BASE_PLAN_YEARLY else BASE_PLAN_MONTHLY) }
        if (pd == null || offer == null) {
            _state.update {
                it.copy(message = tr("Aún no podemos conectar con Google Play. Revisa tu Internet e inténtalo de nuevo."))
            }
            refresh()
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(pd)
            .setOfferToken(offer.offerToken)
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams.build()))
            .build()
        val result = client.launchBillingFlow(activity, flow)
        if (result.responseCode != BillingResponseCode.OK) {
            _state.update { it.copy(message = tr("No se pudo abrir el pago (%1\$s).", result.debugMessage)) }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK -> applyPurchases(purchases.orEmpty(), fromQuery = false)
            BillingResponseCode.USER_CANCELED -> Unit
            BillingResponseCode.ITEM_ALREADY_OWNED -> queryPurchases()
            else -> _state.update { it.copy(message = tr("El pago no se completó. Inténtalo de nuevo.")) }
        }
    }

    private fun applyPurchases(purchases: List<Purchase>, fromQuery: Boolean) {
        var source: PremiumSource? = null
        var pending = false
        for (p in purchases) {
            val ours = p.products.any { it == SUB_ID || it == SUB_MONTHLY_OLD || it == LIFETIME }
            if (!ours) continue
            when (p.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    source = if (LIFETIME in p.products) PremiumSource.LIFETIME
                    else source ?: PremiumSource.SUBSCRIPTION
                    if (!p.isAcknowledged) acknowledge(p)
                }
                Purchase.PurchaseState.PENDING -> pending = true
                else -> Unit
            }
        }
        // Una consulta completa sin compras significa que la suscripción terminó.
        // Una compra nueva sin resultado no quita el Premium que ya tenía.
        if (source != null || fromQuery) savePurchased(source)
        // Compra nueva confirmada (o pago pendiente que por fin se aprobó): celebración
        val wasPending = _state.value.pendingPayment
        val confirmedNow = source != null && (!fromQuery || wasPending)
        if (confirmedNow) _celebrate.value = source
        val restoreAnswer = if (fromQuery && restoring) {
            restoring = false
            when {
                source == PremiumSource.LIFETIME -> tr("Listo: recuperamos tu Premium de por vida.")
                source != null -> tr("Listo: recuperamos tu suscripción Premium.")
                pending -> null
                else -> tr("No encontramos compras de Premium en esta cuenta de Google. Si pagaste con otra cuenta, cámbiala en Google Play y vuelve a intentarlo.")
            }
        } else null
        // Sin compra, el acceso de revisión (si sigue vigente) mantiene Premium
        val effective = source ?: reviewSource()
        _state.update {
            it.copy(
                isPremium = effective != null && !simulatingFree,
                simulatingFree = simulatingFree && effective != null,
                source = effective,
                reviewUntil = reviewUntil(),
                pendingPayment = pending,
                message = when {
                    // La animación de "Pago confirmado" ya lo dice: no hace falta otra ventana
                    confirmedNow -> null
                    pending -> tr("Tu pago está pendiente. Activaremos Premium apenas Google Play lo confirme.")
                    restoreAnswer != null -> restoreAnswer
                    else -> it.message
                },
            )
        }
    }

    private fun acknowledge(p: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
        client.acknowledgePurchase(params) { r ->
            if (r.responseCode != BillingResponseCode.OK) Log.w(TAG, "No se pudo confirmar la compra: ${r.debugMessage}")
        }
    }

    // ------------------------------------------------------------------ utilidades

    fun clearMessage() = _state.update { it.copy(message = null) }

    /** Enlace a la página de Google Play donde el usuario cancela o cambia su suscripción. */
    fun manageSubscriptionUrl(): String =
        "https://play.google.com/store/account/subscriptions?sku=$SUB_ID&package=${app.packageName}"

    private fun initialState(): PremiumState {
        val bought = savedSource() ?: reviewSource()
        // Limpia el antiguo interruptor de "Premium de prueba" si quedó guardado
        if (prefs.contains(KEY_OLD_TEST)) prefs.edit().remove(KEY_OLD_TEST).apply()
        return PremiumState(
            isPremium = bought != null && !simulatingFree,
            simulatingFree = simulatingFree && bought != null,
            source = bought,
            reviewUntil = reviewUntil(),
        )
    }

    private fun savedSource(): PremiumSource? =
        prefs.getString(KEY_SOURCE, null)
            ?.let { n -> PremiumSource.entries.firstOrNull { it.name == n } }
            ?.takeIf { it != PremiumSource.REVIEW }

    // ------------------------------------------------------------------ código de revisión

    /** ¿Esta versión trae un código de revisión configurado? Si no, la opción no se muestra. */
    val reviewCodeAvailable: Boolean get() = BuildConfig.REVIEW_CODE_HASH.isNotBlank()

    private fun reviewUntil(now: Long = System.currentTimeMillis()): Long =
        prefs.getLong(KEY_REVIEW_UNTIL, 0L).takeIf { it > now } ?: 0L

    private fun reviewSource(): PremiumSource? = if (reviewUntil() > 0L) PremiumSource.REVIEW else null

    /**
     * Código para que los revisores de Google Play puedan ver las funciones Premium sin pagar
     * (Play Console › Detalles de acceso). En la app solo está su huella SHA-256 (desde
     * gradle.properties), nunca el código. Da Premium por [REVIEW_DAYS] días en ese teléfono y
     * conviene cambiarlo en cada versión que se sube. Para los usuarios no cambia nada.
     */
    fun redeemReviewCode(input: String): Boolean {
        val expected = BuildConfig.REVIEW_CODE_HASH.lowercase()
        val code = input.trim().uppercase().replace(" ", "")
        if (expected.isBlank() || code.isEmpty()) return false

        // Límite de intentos: tras REVIEW_FREE_ATTEMPTS errores, una espera que se duplica
        // con cada error nuevo (1 min, 2, 4… hasta 1 h). Se guarda aunque cierren la app.
        val now = System.currentTimeMillis()
        val lockedUntil = prefs.getLong(KEY_REVIEW_LOCK_UNTIL, 0L)
        if (now < lockedUntil) {
            _state.update { it.copy(message = tr("Demasiados intentos. Vuelve a intentarlo en %1\$s.", waitText(lockedUntil - now))) }
            return false
        }

        if (!java.security.MessageDigest.isEqual(reviewHash(code).toByteArray(), expected.toByteArray())) {
            val fails = prefs.getInt(KEY_REVIEW_FAILS, 0) + 1
            val edit = prefs.edit().putInt(KEY_REVIEW_FAILS, fails)
            if (fails >= REVIEW_FREE_ATTEMPTS) {
                val step = (fails - REVIEW_FREE_ATTEMPTS).coerceAtMost(6)
                val wait = (60_000L shl step).coerceAtMost(60 * 60_000L)
                edit.putLong(KEY_REVIEW_LOCK_UNTIL, now + wait)
            }
            edit.apply()
            _state.update { it.copy(message = tr("Ese código no es válido.")) }
            return false
        }

        val until = now + REVIEW_DAYS * 24L * 60 * 60 * 1000
        prefs.edit()
            .putLong(KEY_REVIEW_UNTIL, until)
            .remove(KEY_REVIEW_FAILS)
            .remove(KEY_REVIEW_LOCK_UNTIL)
            .apply()
        _state.update {
            it.copy(
                isPremium = !simulatingFree,
                source = it.source?.takeIf { s -> s != PremiumSource.REVIEW } ?: PremiumSource.REVIEW,
                reviewUntil = until,
                message = tr("Código aceptado: tienes todas las funciones Premium durante %1\$s días.", REVIEW_DAYS),
            )
        }
        return true
    }

    /**
     * Huella lenta del código (PBKDF2-HMAC-SHA256). Así, aunque alguien saque la huella del APK,
     * probar combinaciones en su computadora es muchísimo más lento que con un SHA-256 simple.
     * Debe coincidir con REVIEW_CODE_HASH de gradle.properties (mismo salt e iteraciones).
     */
    private fun reviewHash(code: String): String {
        val spec = javax.crypto.spec.PBEKeySpec(
            code.toCharArray(), REVIEW_SALT.toByteArray(Charsets.UTF_8), REVIEW_ITERATIONS, 256,
        )
        return try {
            javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
                .joinToString("") { "%02x".format(it) }
        } finally {
            spec.clearPassword()
        }
    }

    private fun waitText(ms: Long): String {
        val minutes = ((ms + 59_999) / 60_000).toInt()
        return if (minutes <= 1) tr("1 minuto") else tr("%1\$s minutos", minutes)
    }

    private fun savePurchased(source: PremiumSource?) {
        prefs.edit().putString(KEY_SOURCE, source?.name).apply()
    }

    /** Del plan base pedido, la oferta con prueba gratis si el usuario puede usarla; si no, el plan base. */
    private fun pickSubscriptionOffer(pd: ProductDetails, basePlan: String): ProductDetails.SubscriptionOfferDetails? {
        val offers = pd.subscriptionOfferDetails.orEmpty().filter { it.basePlanId == basePlan }
        return offers.firstOrNull { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }
            ?: offers.firstOrNull { it.offerId == null }
            ?: offers.firstOrNull()
    }

    private fun periodText(iso: String): String {
        // Formato ISO 8601: P7D, P1W, P1M…
        val n = iso.filter { it.isDigit() }.toIntOrNull() ?: return iso
        return when {
            iso.endsWith("D") -> if (n == 1) tr("1 día") else tr("%1\$s días", n)
            iso.endsWith("W") -> if (n == 1) tr("1 semana") else tr("%1\$s semanas", n)
            iso.endsWith("M") -> if (n == 1) tr("1 mes") else tr("%1\$s meses", n)
            else -> iso
        }
    }

    companion object {
        private const val TAG = "XyntraPremium"
        /** La suscripción Premium (crear en Play Console con este ID). */
        const val SUB_ID = "xyntra_premium"
        const val BASE_PLAN_MONTHLY = "mensual"
        const val BASE_PLAN_YEARLY = "anual"
        /** IDs viejos: solo para reconocer compras de pruebas anteriores. */
        const val SUB_MONTHLY_OLD = "premium_mensual"
        const val LIFETIME = "premium_de_por_vida"
        private const val KEY_SOURCE = "purchased_source"
        private const val KEY_OLD_TEST = "test_premium"
        private const val KEY_SIMULATE_FREE = "simulate_free"
        private const val KEY_REVIEW_UNTIL = "review_until"
        const val REVIEW_DAYS = 30
        private const val KEY_REVIEW_FAILS = "review_fails"
        private const val KEY_REVIEW_LOCK_UNTIL = "review_lock_until"
        private const val REVIEW_FREE_ATTEMPTS = 5
        private const val REVIEW_SALT = "xyntra-review-v2"
        private const val REVIEW_ITERATIONS = 60_000
    }
}
