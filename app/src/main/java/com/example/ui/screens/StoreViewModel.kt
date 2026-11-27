package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.store.CartItem
import com.example.data.store.CheckoutDraft
import com.example.data.store.CheckoutProviders
import com.example.data.store.CheckoutProvider
import com.example.data.store.CheckoutResult
import com.example.data.store.OrderStatus
import com.example.data.store.PayoutAccountStatus
import com.example.data.store.SellerType
import com.example.data.store.StoreConfig
import com.example.data.store.StoreOrder
import com.example.data.store.StoreProduct
import com.example.data.store.StoreRepository
import com.example.data.store.StoreSeller
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel de la tienda.
 *
 * - Carga el catalogo de Firestore y lo filtra por busqueda y categoria.
 * - Lleva el carrito en memoria y al pagar crea un pedido por renglon,
 *   con la comision ya calculada (StoreConfig.splitSale).
 * - El vendedor publica productos y ve sus ventas separadas:
 *   ventas como tercero (20% para Jose) y ventas como dueno (100% para Jose).
 *
 * El cobro por defecto es DemoCheckout (simulado, no cobra de verdad).
 * Para cobrar de verdad hay que cambiar el CheckoutProvider (ver Checkout.kt
 * y STORE_GUIDE.md). El uid actual se lee de FirebaseAuth, igual que en
 * FirebaseRepository.
 */
class StoreViewModel(
    private val repository: StoreRepository = StoreRepository(),
    private val checkoutProvider: CheckoutProvider = CheckoutProviders.demo()
) : ViewModel() {

    fun currentUid(): String? {
        return try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Throwable) {
            null
        }
    }

    // ---- Catalogo ----

    private val _allProducts = MutableStateFlow<List<StoreProduct>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("Todos")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    val products: StateFlow<List<StoreProduct>> = combine(
        _allProducts, _searchQuery, _selectedCategory
    ) { all, query, category ->
        all.filter { product ->
            val matchesCategory = category == "Todos" || product.category == category
            val matchesQuery = query.isBlank() ||
                product.title.contains(query, ignoreCase = true) ||
                product.description.contains(query, ignoreCase = true) ||
                product.sellerName.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedProduct = MutableStateFlow<StoreProduct?>(null)
    val selectedProduct: StateFlow<StoreProduct?> = _selectedProduct.asStateFlow()

    // ---- Carrito (en memoria) ----

    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()
    val cartTotalCents: Long get() = _cart.value.sumOf { it.lineTotalCents }

    // ---- Vendedor ----

    private val _myProducts = MutableStateFlow<List<StoreProduct>>(emptyList())
    val myProducts: StateFlow<List<StoreProduct>> = _myProducts.asStateFlow()

    private val _mySales = MutableStateFlow<List<StoreOrder>>(emptyList())
    val mySales: StateFlow<List<StoreOrder>> = _mySales.asStateFlow()

    /** Ventas de mis productos de tercero (comision 20% para Jose). */
    val myThirdPartySales: List<StoreOrder>
        get() = _mySales.value.filter { !it.isOwnerProduct }

    /** Ventas de mis productos como dueno (comision 0%, todo para Jose). */
    val myOwnerSales: List<StoreOrder>
        get() = _mySales.value.filter { it.isOwnerProduct }

    val totalSalesCents: Long get() = _mySales.value.sumOf { it.totalCents }
    val totalCommissionCents: Long get() = _mySales.value.sumOf { it.commissionCents }
    val totalSellerEarningsCents: Long get() = _mySales.value.sumOf { it.sellerAmountCents }
    val totalOwnerSalesCents: Long get() = myOwnerSales.sumOf { it.totalCents }

    private val _sellerProfile = MutableStateFlow<StoreSeller?>(null)
    val sellerProfile: StateFlow<StoreSeller?> = _sellerProfile.asStateFlow()

    // ---- Estado general ----

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message.asStateFlow()

    private val _lastOrder = MutableStateFlow<StoreOrder?>(null)
    val lastOrder: StateFlow<StoreOrder?> = _lastOrder.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeActiveProducts().collect { _allProducts.value = it }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategory(category: String) {
        _selectedCategory.value = category
    }

    fun selectProduct(product: StoreProduct?) {
        _selectedProduct.value = product
    }

    fun addToCart(product: StoreProduct, quantity: Long = 1L) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == product.id }
        if (index >= 0) {
            val item = current[index]
            current[index] = item.copy(quantity = item.quantity + quantity)
        } else {
            current.add(CartItem(product, quantity))
        }
        _cart.value = current
    }

    fun removeFromCart(productId: String) {
        _cart.value = _cart.value.filter { it.product.id != productId }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun clearMessage() {
        _message.value = ""
    }

    /** Carga mis productos y mis ventas (hay que estar logueado). */
    fun loadSellerData() {
        val uid = currentUid() ?: return
        viewModelScope.launch {
            _sellerProfile.value = repository.getSeller(uid)
            repository.observeMyProducts(uid).collect { _myProducts.value = it }
        }
        viewModelScope.launch {
            repository.observeOrdersAsSeller(uid).collect { _mySales.value = it }
        }
        // Productos del dueno: sellerId = "owner" (los ve Jose).
        if (uid == StoreConfig.OWNER_SELLER_ID) {
            viewModelScope.launch {
                repository.observeOrdersAsSeller(StoreConfig.OWNER_SELLER_ID)
                    .collect { orders ->
                        _mySales.value = (_mySales.value + orders).distinctBy { it.id }
                    }
            }
        }
    }

    /** Me registro como vendedor. isOwner = true solo si soy Jose, el dueno. */
    fun registerAsSeller(displayName: String, isOwner: Boolean) {
        val uid = currentUid() ?: run {
            _message.value = "Inicia sesión para vender."
            return
        }
        viewModelScope.launch {
            val seller = StoreSeller(
                uid = uid,
                displayName = displayName.trim(),
                sellerType = if (isOwner) SellerType.OWNER else SellerType.THIRD_PARTY,
                payoutAccountStatus = PayoutAccountStatus.NOT_CONNECTED
            )
            if (repository.upsertSeller(seller)) {
                _sellerProfile.value = seller
                _message.value = "Te registraste como vendedor. Conecta tu cuenta de cobro en Stripe Connect para recibir pagos."
            } else {
                _message.value = "No se pudo registrar el vendedor. Revisa tu conexión."
            }
        }
    }

    /**
     * Publico un producto. pricePesos es el precio en pesos (ej. 199.50).
     * Si isOwnerProduct es true, el producto queda como del dueno
     * (sellerId = "owner", comision 0%).
     */
    fun publishProduct(
        title: String,
        description: String,
        pricePesos: Double,
        stock: Long,
        category: String,
        isOwnerProduct: Boolean
    ) {
        val uid = currentUid() ?: run {
            _message.value = "Inicia sesión para publicar."
            return
        }
        if (title.isBlank() || pricePesos <= 0.0 || stock < 0L) {
            _message.value = "Revisa el título, el precio y el stock."
            return
        }
        val sellerId = if (isOwnerProduct) StoreConfig.OWNER_SELLER_ID else uid
        val sellerName = if (isOwnerProduct) {
            StoreConfig.OWNER_DISPLAY_NAME
        } else {
            _sellerProfile.value?.displayName?.ifBlank { "Vendedor" } ?: "Vendedor"
        }
        viewModelScope.launch {
            _isLoading.value = true
            val product = StoreProduct(
                sellerId = sellerId,
                sellerName = sellerName,
                title = title.trim(),
                description = description.trim(),
                priceCents = StoreConfig.pesosToCents(pricePesos),
                currency = StoreConfig.CURRENCY,
                category = category,
                stock = stock,
                active = true,
                sellerType = if (isOwnerProduct) SellerType.OWNER else SellerType.THIRD_PARTY,
                createdAt = System.currentTimeMillis()
            )
            val id = repository.createProduct(product)
            _isLoading.value = false
            _message.value = if (id != null) {
                "Producto publicado: $title"
            } else {
                "No se pudo publicar el producto."
            }
        }
    }

    fun setProductActive(product: StoreProduct, active: Boolean) {
        viewModelScope.launch {
            repository.setProductActive(product.id, active)
        }
    }

    /**
     * Paga el carrito. Crea un pedido por renglon (con su comision) y luego
     * cobra el total con el CheckoutProvider configurado.
     * Con DemoCheckout el pago es simulado y el pedido queda como PAGADO.
     */
    fun checkoutCart() {
        val buyerId = currentUid() ?: run {
            _message.value = "Inicia sesión para comprar."
            return
        }
        val items = _cart.value
        if (items.isEmpty()) {
            _message.value = "Tu carrito está vacío."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            val createdOrders = mutableListOf<StoreOrder>()
            for (item in items) {
                val order = repository.createOrder(buyerId, item.product, item.quantity)
                if (order != null) createdOrders.add(order)
            }
            if (createdOrders.isEmpty()) {
                _isLoading.value = false
                _message.value = "No se pudo crear el pedido."
                return@launch
            }
            val total = createdOrders.sumOf { it.totalCents }
            val result = checkoutProvider.checkout(
                CheckoutDraft(
                    orderId = createdOrders.first().id,
                    buyerId = buyerId,
                    totalCents = total,
                    currency = StoreConfig.CURRENCY,
                    description = "Compra en Social Swingers (${createdOrders.size} producto(s))"
                )
            )
            when (result) {
                is CheckoutResult.Success -> {
                    for (order in createdOrders) {
                        repository.updateOrderStatus(order.id, OrderStatus.PAID)
                    }
                    _lastOrder.value = createdOrders.first()
                    clearCart()
                    _message.value = "Pago exitoso. Referencia: ${result.paymentReference}"
                }
                is CheckoutResult.Cancelled -> {
                    _message.value = "Pago cancelado. Tu pedido quedó pendiente."
                }
                is CheckoutResult.Failed -> {
                    _message.value = "No se pudo pagar: ${result.reason}"
                }
            }
            _isLoading.value = false
        }
    }
}
