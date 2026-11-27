package com.example.data.store

import kotlinx.coroutines.delay

/**
 * Cobro de la tienda.
 *
 * IMPORTANTE: el cobro real NO funciona solo con este codigo.
 * Jose debe conectar su cuenta de cobro y eso se hace FUERA de la app,
 * en la pagina segura del proveedor (Stripe Connect). Aqui NO se guardan
 * CLABE, numero de cuenta, claves ni tokens. Ver STORE_GUIDE.md.
 *
 * Por defecto la app usa DemoCheckout (simulado, solo para pruebas).
 * Para cobrar de verdad hay que activar StripeCheckout o PlayBilling
 * y poner ahi los datos de la cuenta de Jose.
 */

/** Datos minimos para cobrar un pedido. */
data class CheckoutDraft(
    val orderId: String,
    val buyerId: String,
    val totalCents: Long,
    val currency: String = StoreConfig.CURRENCY,
    val description: String
)

sealed interface CheckoutResult {
    data class Success(val paymentReference: String) : CheckoutResult
    data object Cancelled : CheckoutResult
    data class Failed(val reason: String) : CheckoutResult
}

interface CheckoutProvider {
    val id: String
    val displayName: String
    suspend fun checkout(draft: CheckoutDraft): CheckoutResult
}

/**
 * Cobro simulado, SOLO PARA PRUEBAS.
 * Siempre devuelve exito despues de una pausa corta, sin cobrar nada
 * de verdad. Nunca usar en produccion como cobro real.
 */
class DemoCheckoutProvider : CheckoutProvider {
    override val id: String = "demo"
    override val displayName: String = "Demo (pruebas, no cobra)"

    override suspend fun checkout(draft: CheckoutDraft): CheckoutResult {
        delay(900)
        return CheckoutResult.Success(
            paymentReference = "demo_" + draft.orderId + "_" + System.currentTimeMillis()
        )
    }
}

/**
 * PLACEHOLDER de Stripe Connect.
 *
 * Para activarlo Jose debe:
 * 1. Crear su cuenta en Stripe y activar Stripe Connect (ver STORE_GUIDE.md).
 * 2. En la pagina segura de Stripe, conectar su banco (ahi pone su CLABE,
 *    nunca en la app ni en el chat).
 * 3. Poner su ID de cuenta Connect (empieza con "acct_") en el servidor /
 *    backend, y su clave publicable con el plugin de Secrets, NUNCA en el
 *    codigo subido a GitHub.
 * 4. Implementar el cobro con el SDK de Stripe y un backend que cree el
 *    PaymentIntent y reparta el pago (comision para Jose con
 *    application_fee_amount).
 *
 * Mientras eso no este hecho, este proveedor devuelve Failed a proposito.
 */
class StripeConnectCheckoutProvider : CheckoutProvider {
    override val id: String = "stripe_connect"
    override val displayName: String = "Stripe Connect (por configurar)"

    override suspend fun checkout(draft: CheckoutDraft): CheckoutResult {
        return CheckoutResult.Failed(
            "Stripe Connect no esta configurado. Jose debe conectar su cuenta " +
                "en la pagina segura de Stripe (ver STORE_GUIDE.md). " +
                "Cuenta placeholder: " + StoreConfig.STRIPE_CONNECT_ACCOUNT_ID_PLACEHOLDER
        )
    }
}

/**
 * PLACEHOLDER de Google Play Billing.
 *
 * Para activarlo Jose debe crear los productos en Google Play Console
 * (producto de ejemplo: StoreConfig.PLAY_BILLING_PRODUCT_ID_PLACEHOLDER),
 * agregar la libreria de Play Billing en app/build.gradle.kts y
 * conectar el flujo de compra. Solo sirve si la app se publica en
 * Google Play; en APKPure / GitHub Releases no aplica.
 * Mientras eso no este hecho, devuelve Failed a proposito.
 */
class PlayBillingCheckoutProvider : CheckoutProvider {
    override val id: String = "play_billing"
    override val displayName: String = "Google Play Billing (por configurar)"

    override suspend fun checkout(draft: CheckoutDraft): CheckoutResult {
        return CheckoutResult.Failed(
            "Google Play Billing no esta configurado. Hay que crear el producto " +
                "en Play Console y agregar la libreria de Billing (ver STORE_GUIDE.md)."
        )
    }
}

/** Proveedores disponibles. Por defecto: demo (pruebas). */
object CheckoutProviders {
    fun demo(): CheckoutProvider = DemoCheckoutProvider()
    fun stripeConnect(): CheckoutProvider = StripeConnectCheckoutProvider()
    fun playBilling(): CheckoutProvider = PlayBillingCheckoutProvider()
}
