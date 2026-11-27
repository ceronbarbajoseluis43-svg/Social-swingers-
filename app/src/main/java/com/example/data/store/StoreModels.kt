package com.example.data.store

import com.google.firebase.firestore.DocumentSnapshot

/** Tipo de vendedor de un producto. */
enum class SellerType {
    /** Producto de Jose, el dueno: comision 0%, se queda el 100%. */
    OWNER,
    /** Producto de otro vendedor: 20% para Jose, 80% para el vendedor. */
    THIRD_PARTY
}

/** Estado de un pedido de la tienda. */
enum class OrderStatus(val labelEsMx: String) {
    PENDING("Pendiente"),
    PAID("Pagado"),
    SHIPPED("Enviado"),
    DELIVERED("Entregado"),
    CANCELLED("Cancelado")
}

/** Estado de la cuenta de cobro de un vendedor (Stripe Connect). */
enum class PayoutAccountStatus(val labelEsMx: String) {
    NOT_CONNECTED("Sin conectar"),
    PENDING("En revisión"),
    CONNECTED("Conectada")
}

/**
 * Producto de la tienda. Coleccion Firestore: "store_products".
 * El precio se guarda en centavos (priceCents: Long).
 */
data class StoreProduct(
    val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val description: String = "",
    val priceCents: Long = 0L,
    val currency: String = StoreConfig.CURRENCY,
    val category: String = "Otros",
    val imageUrl: String = "",
    val stock: Long = 0L,
    val active: Boolean = true,
    val sellerType: SellerType = SellerType.THIRD_PARTY,
    val createdAt: Long = 0L
) {
    /** True si es producto del dueno (Jose): comision 0%. */
    val isOwnerProduct: Boolean
        get() = sellerType == SellerType.OWNER || sellerId == StoreConfig.OWNER_SELLER_ID

    fun toMap(): Map<String, Any?> = mapOf(
        "sellerId" to sellerId,
        "sellerName" to sellerName,
        "title" to title,
        "description" to description,
        "priceCents" to priceCents,
        "currency" to currency,
        "category" to category,
        "imageUrl" to imageUrl,
        "stock" to stock,
        "active" to active,
        "sellerType" to sellerType.name,
        "isOwnerProduct" to isOwnerProduct,
        "createdAt" to createdAt
    )

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): StoreProduct {
            val sellerId = doc.getString("sellerId") ?: ""
            val typeName = doc.getString("sellerType")
            val type = try {
                if (typeName != null) SellerType.valueOf(typeName) else SellerType.THIRD_PARTY
            } catch (_: Throwable) {
                SellerType.THIRD_PARTY
            }
            return StoreProduct(
                id = doc.id,
                sellerId = sellerId,
                sellerName = doc.getString("sellerName") ?: "Vendedor",
                title = doc.getString("title") ?: "",
                description = doc.getString("description") ?: "",
                priceCents = doc.getLong("priceCents") ?: 0L,
                currency = doc.getString("currency") ?: StoreConfig.CURRENCY,
                category = doc.getString("category") ?: "Otros",
                imageUrl = doc.getString("imageUrl") ?: "",
                stock = doc.getLong("stock") ?: 0L,
                active = doc.getBoolean("active") ?: true,
                sellerType = if (sellerId == StoreConfig.OWNER_SELLER_ID) SellerType.OWNER else type,
                createdAt = doc.getLong("createdAt") ?: 0L
            )
        }
    }
}

/**
 * Pedido de la tienda. Coleccion Firestore: "store_orders".
 * commissionCents y sellerAmountCents se calculan con StoreConfig.splitSale()
 * en el cliente al crear el pedido; la validacion real debe hacerse en el
 * servidor (Cloud Functions), ver STORE_GUIDE.md.
 */
data class StoreOrder(
    val id: String = "",
    val buyerId: String = "",
    val sellerId: String = "",
    val sellerType: SellerType = SellerType.THIRD_PARTY,
    val productId: String = "",
    val productTitle: String = "",
    val quantity: Long = 1L,
    val totalCents: Long = 0L,
    val commissionCents: Long = 0L,
    val sellerAmountCents: Long = 0L,
    val currency: String = StoreConfig.CURRENCY,
    val status: OrderStatus = OrderStatus.PENDING,
    val createdAt: Long = 0L
) {
    val isOwnerProduct: Boolean
        get() = sellerType == SellerType.OWNER || sellerId == StoreConfig.OWNER_SELLER_ID

    fun toMap(): Map<String, Any?> = mapOf(
        "buyerId" to buyerId,
        "sellerId" to sellerId,
        "sellerType" to sellerType.name,
        "productId" to productId,
        "productTitle" to productTitle,
        "quantity" to quantity,
        "totalCents" to totalCents,
        "commissionCents" to commissionCents,
        "sellerAmountCents" to sellerAmountCents,
        "currency" to currency,
        "status" to status.name,
        "createdAt" to createdAt
    )

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): StoreOrder {
            val status = try {
                OrderStatus.valueOf(doc.getString("status") ?: "PENDING")
            } catch (_: Throwable) {
                OrderStatus.PENDING
            }
            val type = try {
                SellerType.valueOf(doc.getString("sellerType") ?: "THIRD_PARTY")
            } catch (_: Throwable) {
                SellerType.THIRD_PARTY
            }
            return StoreOrder(
                id = doc.id,
                buyerId = doc.getString("buyerId") ?: "",
                sellerId = doc.getString("sellerId") ?: "",
                sellerType = type,
                productId = doc.getString("productId") ?: "",
                productTitle = doc.getString("productTitle") ?: "",
                quantity = doc.getLong("quantity") ?: 1L,
                totalCents = doc.getLong("totalCents") ?: 0L,
                commissionCents = doc.getLong("commissionCents") ?: 0L,
                sellerAmountCents = doc.getLong("sellerAmountCents") ?: 0L,
                currency = doc.getString("currency") ?: StoreConfig.CURRENCY,
                status = status,
                createdAt = doc.getLong("createdAt") ?: 0L
            )
        }
    }
}

/**
 * Perfil de vendedor. Coleccion Firestore: "store_sellers" (documento = uid).
 * payoutAccountStatus indica si conecto su cuenta de Stripe Connect.
 * NUNCA se guardan aqui CLABE, cuenta bancaria ni claves.
 */
data class StoreSeller(
    val uid: String = "",
    val displayName: String = "",
    val sellerType: SellerType = SellerType.THIRD_PARTY,
    val payoutAccountStatus: PayoutAccountStatus = PayoutAccountStatus.NOT_CONNECTED,
    val totalSalesCents: Long = 0L,
    val totalCommissionCents: Long = 0L,
    val totalOwnerSalesCents: Long = 0L
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "displayName" to displayName,
        "sellerType" to sellerType.name,
        "payoutAccountStatus" to payoutAccountStatus.name,
        "totalSalesCents" to totalSalesCents,
        "totalCommissionCents" to totalCommissionCents,
        "totalOwnerSalesCents" to totalOwnerSalesCents
    )

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): StoreSeller {
            val type = try {
                SellerType.valueOf(doc.getString("sellerType") ?: "THIRD_PARTY")
            } catch (_: Throwable) {
                SellerType.THIRD_PARTY
            }
            val payout = try {
                PayoutAccountStatus.valueOf(doc.getString("payoutAccountStatus") ?: "NOT_CONNECTED")
            } catch (_: Throwable) {
                PayoutAccountStatus.NOT_CONNECTED
            }
            return StoreSeller(
                uid = doc.id,
                displayName = doc.getString("displayName") ?: "",
                sellerType = type,
                payoutAccountStatus = payout,
                totalSalesCents = doc.getLong("totalSalesCents") ?: 0L,
                totalCommissionCents = doc.getLong("totalCommissionCents") ?: 0L,
                totalOwnerSalesCents = doc.getLong("totalOwnerSalesCents") ?: 0L
            )
        }
    }
}

/** Pago a un vendedor. Coleccion Firestore: "store_payouts". */
data class StorePayout(
    val id: String = "",
    val sellerId: String = "",
    val amountCents: Long = 0L,
    val currency: String = StoreConfig.CURRENCY,
    val status: String = "pending",
    val createdAt: Long = 0L
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "sellerId" to sellerId,
        "amountCents" to amountCents,
        "currency" to currency,
        "status" to status,
        "createdAt" to createdAt
    )
}

/** Un renglon del carrito (en memoria, no se guarda en Firestore). */
data class CartItem(
    val product: StoreProduct,
    val quantity: Long = 1L
) {
    val lineTotalCents: Long get() = product.priceCents * quantity
}
