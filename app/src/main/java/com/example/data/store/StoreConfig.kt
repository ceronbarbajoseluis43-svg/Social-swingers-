package com.example.data.store

import java.text.NumberFormat
import java.util.Locale

/**
 * Configuracion central de la tienda (marketplace) de Social Swingers.
 *
 * Modelo de comision (lo decide Jose, el dueno de la app):
 * - Productos de otros vendedores (THIRD_PARTY): 20% para Jose, 80% para el vendedor.
 * - Productos del dueno (OWNER, sellerId = "owner"): 0% de comision, 100% para Jose.
 *
 * Ejemplo con una venta de $100.00 MXN (10_000 centavos):
 * - Tercero: comision = $20.00, vendedor = $80.00.
 * - Dueno:   comision = $0.00,  Jose    = $100.00.
 *
 * Los precios SIEMPRE se guardan en centavos como Long para no perder
 * dinero con errores de punto flotante. Solo al mostrarlos se convierten
 * a pesos. Para cambiar la comision, cambia unicamente COMMISSION_RATE aqui.
 */
object StoreConfig {
    /** Comision que se queda Jose por cada venta de un tercero (0.20 = 20%). */
    const val COMMISSION_RATE: Double = 0.20

    /** Comision de los productos del dueno: 0, el dueno se queda el 100%. */
    const val OWNER_COMMISSION_RATE: Double = 0.0

    /** Moneda de la tienda. */
    const val CURRENCY: String = "MXN"

    /**
     * Identificador del vendedor dueno. Los productos de Jose llevan
     * sellerId = "owner" y sellerType = OWNER.
     */
    const val OWNER_SELLER_ID: String = "owner"
    const val OWNER_DISPLAY_NAME: String = "Social Swingers (dueño)"

    /** Categorias disponibles en la tienda. */
    val STORE_CATEGORIES: List<String> = listOf(
        "Ropa",
        "Accesorios",
        "Belleza",
        "Hogar",
        "Digital",
        "Otros"
    )

    /**
     * PLACEHOLDER — NO es una cuenta real.
     * Aqui va el ID de la cuenta de Stripe Connect de Jose
     * (empieza con "acct_"), que el pone en su pagina segura de Stripe.
     * NUNCA pongas CLABE, numero de cuenta ni claves aqui ni en el chat.
     * El cobro se hace SOLO por Stripe Connect / el proveedor de pagos,
     * en su propia pagina segura. Ver STORE_GUIDE.md.
     */
    const val STRIPE_CONNECT_ACCOUNT_ID_PLACEHOLDER: String = "acct_TU_CUENTA_DE_STRIPE_CONNECT"

    /** IDs de producto de Google Play Billing (placeholder, se llenan en Play Console). */
    const val PLAY_BILLING_PRODUCT_ID_PLACEHOLDER: String = "producto_ejemplo_1"

    /**
     * Reparte una venta entre comision de Jose y pago al vendedor.
     *
     * Redondeo: Math.round() (medio centavo hacia arriba) sobre la comision,
     * y el vendedor recibe exactamente total - comision, asi la suma
     * siempre cuadra: comisionCents + sellerAmountCents == totalCents.
     *
     * @param totalCents total de la venta en centavos.
     * @param isOwnerProduct true si es producto del dueno (comision 0%).
     */
    fun splitSale(totalCents: Long, isOwnerProduct: Boolean): SaleSplit {
        require(totalCents >= 0) { "totalCents no puede ser negativo" }
        val rate = if (isOwnerProduct) OWNER_COMMISSION_RATE else COMMISSION_RATE
        val commissionCents = Math.round(totalCents * rate)
        return SaleSplit(
            totalCents = totalCents,
            commissionCents = commissionCents,
            sellerAmountCents = totalCents - commissionCents
        )
    }

    /** Convierte pesos (ej. 199.50) a centavos (19950). */
    fun pesosToCents(pesos: Double): Long = Math.round(pesos * 100.0)

    /** Formatea centavos como moneda mexicana, ej. "$199.50 MXN". */
    fun formatPriceCents(priceCents: Long, currency: String = CURRENCY): String {
        return try {
            val format = NumberFormat.getCurrencyInstance(Locale("es", "MX"))
            format.format(priceCents / 100.0) + " " + currency
        } catch (_: Throwable) {
            "$" + "%.2f".format(priceCents / 100.0) + " " + currency
        }
    }
}

/** Resultado del reparto de una venta. */
data class SaleSplit(
    val totalCents: Long,
    val commissionCents: Long,
    val sellerAmountCents: Long
)
