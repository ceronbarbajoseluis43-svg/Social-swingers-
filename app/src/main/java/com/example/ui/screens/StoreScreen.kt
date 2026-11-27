package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.store.StoreConfig
import com.example.data.store.StoreProduct

/**
 * Tienda (marketplace).
 *
 * - Catalogo con buscador y filtro por categoria.
 * - Cada tarjeta muestra el precio, el vendedor y si es producto del dueno
 *   (100% para Jose) o de un tercero (20% de comision para Jose).
 * - Al tocar un producto se abre el detalle con cantidad y compra.
 * - El carrito es en memoria; al pagar se crean los pedidos en Firestore.
 *
 * Solo para mayores de 18 anos. Solo productos legales.
 */
@Composable
fun StoreScreen(
    viewModel: StoreViewModel,
    onOpenSellerDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val products by viewModel.products.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val category by viewModel.selectedCategory.collectAsState()
    val cart by viewModel.cart.collectAsState()
    val selected by viewModel.selectedProduct.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val message by viewModel.message.collectAsState()
    var quantity by remember { mutableStateOf(1L) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Store, contentDescription = "Tienda")
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Tienda",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onOpenSellerDashboard) {
                Text("Vender")
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Otros venden y Jose se queda el 20% de comision. " +
                "Los productos del dueño no pagan comision: el 100% es para Jose.",
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.setSearchQuery(it) },
            label = { Text("Buscar en la tienda") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Todos") + StoreConfig.STORE_CATEGORIES) { cat ->
                AssistChip(
                    onClick = { viewModel.setCategory(cat) },
                    label = { Text(cat) }
                )
            }
        }

        if (message.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { viewModel.clearMessage() }) { Text("Cerrar") }
        }

        Spacer(Modifier.height(8.dp))
        if (isLoading) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        if (products.isEmpty() && !isLoading) {
            Text(
                text = "Todavía no hay productos en esta categoría. " +
                    "Sé el primero en vender con el botón Vender.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(products, key = { it.id }) { product ->
                ProductCard(
                    product = product,
                    onClick = {
                        quantity = 1L
                        viewModel.selectProduct(product)
                    },
                    onAddToCart = { viewModel.addToCart(product, 1L) }
                )
            }
        }

        if (cart.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { viewModel.checkoutCart() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.ShoppingBag, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Pagar carrito (${cart.sumOf { it.quantity }}): " +
                        StoreConfig.formatPriceCents(viewModel.cartTotalCents)
                )
            }
            TextButton(onClick = { viewModel.clearCart() }) { Text("Vaciar carrito") }
        }
    }

    selected?.let { product ->
        quantity = quantity.coerceAtLeast(1L)
        AlertDialog(
            onDismissRequest = { viewModel.selectProduct(null) },
            title = { Text(product.title) },
            text = {
                Column {
                    Text(product.description.ifBlank { "Sin descripción." })
                    Spacer(Modifier.height(8.dp))
                    Text("Vendedor: ${product.sellerName}")
                    Text(
                        if (product.isOwnerProduct) {
                            "Producto del dueño: sin comisión, 100% para Jose."
                        } else {
                            "Venta de tercero: 20% de comisión para Jose."
                        }
                    )
                    Text("Precio: " + StoreConfig.formatPriceCents(product.priceCents))
                    Text("Stock: ${product.stock}")
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { if (quantity > 1L) quantity -= 1L }) {
                            Text("−")
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("Cantidad: $quantity")
                        Spacer(Modifier.width(12.dp))
                        OutlinedButton(onClick = { quantity += 1L }) { Text("+") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Total: " + StoreConfig.formatPriceCents(product.priceCents * quantity),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addToCart(product, quantity)
                    viewModel.selectProduct(null)
                }) { Text("Agregar al carrito") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.selectProduct(null) }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun ProductCard(
    product: StoreProduct,
    onClick: () -> Unit,
    onAddToCart: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(product.title, fontWeight = FontWeight.Bold)
            Text(
                if (product.isOwnerProduct) {
                    "Del dueño • Sin comisión"
                } else {
                    "Vendedor: ${product.sellerName} • Comisión 20% para Jose"
                },
                style = MaterialTheme.typography.bodySmall
            )
            if (product.description.isNotBlank()) {
                Text(product.description, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    StoreConfig.formatPriceCents(product.priceCents),
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                Text("Stock: ${product.stock}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onAddToCart) { Text("Agregar") }
            }
        }
    }
}
