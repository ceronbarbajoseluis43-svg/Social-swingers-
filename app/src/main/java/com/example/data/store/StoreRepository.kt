package com.example.data.store

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Acceso a Firestore para la tienda. Sigue el mismo estilo de
 * FirebaseRepository: si Firebase no esta disponible, las lecturas
 * devuelven vacio y las escrituras no hacen nada, sin crashear la app.
 *
 * Colecciones:
 * - store_products : productos publicados (activos visibles para todos).
 * - store_orders   : pedidos, con comision ya calculada.
 * - store_sellers  : perfil de cada vendedor (documento = uid).
 * - store_payouts  : pagos a vendedores (los crea Jose / su backend).
 */
class StoreRepository(
    private val firestoreProvider: () -> FirebaseFirestore? = {
        try {
            FirebaseFirestore.getInstance()
        } catch (_: Throwable) {
            null
        }
    }
) {
    private val firestore: FirebaseFirestore? by lazy { firestoreProvider() }

    private fun productsRef() = firestore?.collection("store_products")
    private fun ordersRef() = firestore?.collection("store_orders")
    private fun sellersRef() = firestore?.collection("store_sellers")
    private fun payoutsRef() = firestore?.collection("store_payouts")

    // ---- Productos ----

    /** Productos activos, en tiempo real, ordenados por fecha (mas nuevos primero). */
    fun observeActiveProducts(): Flow<List<StoreProduct>> = callbackFlow {
        val ref = productsRef()
        if (ref == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        var registration: com.google.firebase.firestore.ListenerRegistration? = null
        try {
            registration = ref.whereEqualTo("active", true)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    trySend(snapshot?.documents.orEmpty().map { StoreProduct.fromSnapshot(it) })
                }
        } catch (_: Throwable) {
            trySend(emptyList())
        }
        awaitClose { registration?.remove() }
    }

    /** Productos de un vendedor (activos e inactivos), en tiempo real. */
    fun observeMyProducts(sellerId: String): Flow<List<StoreProduct>> = callbackFlow {
        val ref = productsRef()
        if (ref == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        var registration: com.google.firebase.firestore.ListenerRegistration? = null
        try {
            registration = ref.whereEqualTo("sellerId", sellerId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    trySend(snapshot?.documents.orEmpty().map { StoreProduct.fromSnapshot(it) })
                }
        } catch (_: Throwable) {
            trySend(emptyList())
        }
        awaitClose { registration?.remove() }
    }

    suspend fun getProduct(productId: String): StoreProduct? {
        val ref = productsRef() ?: return null
        return try {
            val doc = ref.document(productId).get().await()
            if (doc.exists()) StoreProduct.fromSnapshot(doc) else null
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Publica un producto. El vendedor solo puede publicar con SU sellerId;
     * las reglas de Firestore (firestore.store.rules.example) lo refuerzan.
     * Si sellerId es el del dueno ("owner"), el producto queda como OWNER.
     */
    suspend fun createProduct(product: StoreProduct): String? {
        val ref = productsRef() ?: return null
        return try {
            val doc = ref.document()
            val toSave = product.copy(
                id = doc.id,
                createdAt = System.currentTimeMillis(),
                sellerType = if (product.sellerId == StoreConfig.OWNER_SELLER_ID) {
                    SellerType.OWNER
                } else {
                    SellerType.THIRD_PARTY
                }
            )
            doc.set(toSave.toMap()).await()
            doc.id
        } catch (_: Throwable) {
            null
        }
    }

    /** Edita un producto propio (titulo, descripcion, precio, stock, categoria, activo). */
    suspend fun updateProduct(product: StoreProduct): Boolean {
        val ref = productsRef() ?: return false
        if (product.id.isBlank()) return false
        return try {
            ref.document(product.id).set(product.toMap()).await()
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun setProductActive(productId: String, active: Boolean): Boolean {
        val ref = productsRef() ?: return false
        return try {
            ref.document(productId).update("active", active).await()
            true
        } catch (_: Throwable) {
            false
        }
    }

    // ---- Pedidos ----

    /**
     * Crea un pedido con la comision ya calculada por StoreConfig.splitSale().
     * El comprador es buyerId, el vendedor es product.sellerId.
     * Si el producto es del dueno, comision = 0 y todo es para Jose.
     */
    suspend fun createOrder(
        buyerId: String,
        product: StoreProduct,
        quantity: Long
    ): StoreOrder? {
        val ref = ordersRef() ?: return null
        if (quantity < 1L) return null
        val total = product.priceCents * quantity
        val split = StoreConfig.splitSale(total, product.isOwnerProduct)
        val order = StoreOrder(
            buyerId = buyerId,
            sellerId = product.sellerId,
            sellerType = if (product.isOwnerProduct) SellerType.OWNER else SellerType.THIRD_PARTY,
            productId = product.id,
            productTitle = product.title,
            quantity = quantity,
            totalCents = split.totalCents,
            commissionCents = split.commissionCents,
            sellerAmountCents = split.sellerAmountCents,
            currency = product.currency,
            status = OrderStatus.PENDING,
            createdAt = System.currentTimeMillis()
        )
        return try {
            val doc = ref.document()
            ref.document(doc.id).set(order.copy(id = doc.id).toMap()).await()
            order.copy(id = doc.id)
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun updateOrderStatus(orderId: String, status: OrderStatus): Boolean {
        val ref = ordersRef() ?: return false
        return try {
            ref.document(orderId).update("status", status.name).await()
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Pedidos donde yo soy el vendedor (mis ventas). */
    fun observeOrdersAsSeller(sellerId: String): Flow<List<StoreOrder>> = callbackFlow {
        val ref = ordersRef()
        if (ref == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        var registration: com.google.firebase.firestore.ListenerRegistration? = null
        try {
            registration = ref.whereEqualTo("sellerId", sellerId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    trySend(snapshot?.documents.orEmpty().map { StoreOrder.fromSnapshot(it) })
                }
        } catch (_: Throwable) {
            trySend(emptyList())
        }
        awaitClose { registration?.remove() }
    }

    /** Pedidos donde yo soy el comprador (mis compras). */
    fun observeOrdersAsBuyer(buyerId: String): Flow<List<StoreOrder>> = callbackFlow {
        val ref = ordersRef()
        if (ref == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        var registration: com.google.firebase.firestore.ListenerRegistration? = null
        try {
            registration = ref.whereEqualTo("buyerId", buyerId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    trySend(snapshot?.documents.orEmpty().map { StoreOrder.fromSnapshot(it) })
                }
        } catch (_: Throwable) {
            trySend(emptyList())
        }
        awaitClose { registration?.remove() }
    }

    // ---- Vendedores y pagos ----

    suspend fun getSeller(uid: String): StoreSeller? {
        val ref = sellersRef() ?: return null
        return try {
            val doc = ref.document(uid).get().await()
            if (doc.exists()) StoreSeller.fromSnapshot(doc) else null
        } catch (_: Throwable) {
            null
        }
    }

    /** Registra o actualiza mi perfil de vendedor. No guarda datos bancarios. */
    suspend fun upsertSeller(seller: StoreSeller): Boolean {
        val ref = sellersRef() ?: return false
        return try {
            ref.document(seller.uid).set(seller.toMap()).await()
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun createPayout(payout: StorePayout): String? {
        val ref = payoutsRef() ?: return null
        return try {
            val doc = ref.document()
            doc.set(payout.copy(id = doc.id).toMap()).await()
            doc.id
        } catch (_: Throwable) {
            null
        }
    }
}
