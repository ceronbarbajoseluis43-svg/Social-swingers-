package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.data.store.StoreOrder

/**
 * Panel del vendedor.
 *
 * - Registro como vendedor (tercero o dueno).
 * - Publicar producto: titulo, descripcion, precio en pesos, stock, categoria.
 * - Mis productos, con interruptor para activar / pausar.
 * - Mis ventas separadas en dos listas:
 *   1. "Mis ventas como vendedor" (terceros): 20% de comision para Jose.
 *   2. "Mis ventas como dueño": 0% de comision, 100% para Jose.
 * - Mis ganancias: ventas totales, comision pagada a Jose y ganancia del vendedor.
 *
 * El cobro se conecta SOLO en la pagina segura de Stripe Connect.
 * Aqui no se piden ni se guardan CLABE, cuentas ni claves.
 */
@Composable
fun SellerDashboardScreen(
    viewModel: StoreViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val seller by viewModel.sellerProfile.collectAsState()
    val myProducts by viewModel.myProducts.collectAsState()
    val thirdPartySales = viewModel.myThirdPartySales
    val ownerSales = viewModel.myOwnerSales
    val message by viewModel.message.collectAsState()

    var displayName by remember { mutableStateOf("") }
    var isOwner by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var stockText by remember { mutableStateOf("1") }
    var category by remember { mutableStateOf("Otros") }
    var productIsOwner by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Mi tienda",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onBack) { Text("Volver") }
            }
            Text(
                "Terceros: Jose se queda el 20% y tu el 80%. " +
                    "Productos del dueño: 0% de comisión, 100% para Jose.",
                style = MaterialTheme.typography.bodySmall
            )
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { viewModel.clearMessage() }) { Text("Cerrar") }
            }
        }

        if (seller == null) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Regístrate como vendedor", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Nombre para mostrar en la tienda") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isOwner,
                                onCheckedChange = { isOwner = it }
                            )
                            Text("Soy Jose, el dueño de la app")
                        }
                        Button(
                            onClick = { viewModel.registerAsSeller(displayName, isOwner) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Registrarme como vendedor") }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Para recibir pagos conecta tu cuenta en la página segura " +
                                "de Stripe Connect. No compartas tu CLABE por chat.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        } else {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Mis ganancias", fontWeight = FontWeight.Bold)
                        Text("Ventas totales: " + StoreConfig.formatPriceCents(viewModel.totalSalesCents))
                        Text("Comisión para Jose (20% terceros): " + StoreConfig.formatPriceCents(viewModel.totalCommissionCents))
                        Text("Mi ganancia como vendedor: " + StoreConfig.formatPriceCents(viewModel.totalSellerEarningsCents))
                        Text("Ventas como dueño (100% para Jose): " + StoreConfig.formatPriceCents(viewModel.totalOwnerSalesCents))
                        Text(
                            "Cuenta de cobro: ${seller?.payoutAccountStatus?.labelEsMx}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                Text("Publicar un producto", fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Precio en pesos (ej. 199.50)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it },
                    label = { Text("Stock") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = productIsOwner,
                        onCheckedChange = { productIsOwner = it }
                    )
                    Text("Es producto del dueño (sin comisión)")
                }
                Text(
                    "Solo productos legales y para mayores de 18 años.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = {
                        viewModel.publishProduct(
                            title = title,
                            description = description,
                            pricePesos = priceText.toDoubleOrNull() ?: 0.0,
                            stock = stockText.toLongOrNull() ?: 0L,
                            category = category,
                            isOwnerProduct = productIsOwner
                        )
                        title = ""
                        description = ""
                        priceText = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Publicar producto") }
            }
        }

        item { Text("Mis productos", fontWeight = FontWeight.Bold) }
        if (myProducts.isEmpty()) {
            item { Text("Aún no tienes productos publicados.") }
        }
        items(myProducts, key = { it.id }) { product ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(product.title, fontWeight = FontWeight.Bold)
                        Text(StoreConfig.formatPriceCents(product.priceCents))
                        Text(
                            if (product.isOwnerProduct) "Del dueño • Sin comisión" else "Tercero • Comisión 20%",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = product.active,
                        onCheckedChange = { viewModel.setProductActive(product, it) }
                    )
                }
            }
        }

        item { Text("Mis ventas como vendedor (terceros)", fontWeight = FontWeight.Bold) }
        if (thirdPartySales.isEmpty()) {
            item { Text("Sin ventas de tercero todavía.") }
        }
        items(thirdPartySales, key = { it.id }) { order ->
            OrderRow(order)
        }

        item { Text("Mis ventas como dueño", fontWeight = FontWeight.Bold) }
        if (ownerSales.isEmpty()) {
            item { Text("Sin ventas como dueño todavía.") }
        }
        items(ownerSales, key = { it.id }) { order ->
            OrderRow(order)
        }

        item {
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Volver a la tienda")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OrderRow(order: StoreOrder) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(order.productTitle, fontWeight = FontWeight.Bold)
            Text("Cantidad: ${order.quantity} • Estado: ${order.status.labelEsMx}")
            Text("Total: " + StoreConfig.formatPriceCents(order.totalCents))
            Text("Comisión para Jose: " + StoreConfig.formatPriceCents(order.commissionCents))
            Text("Para el vendedor: " + StoreConfig.formatPriceCents(order.sellerAmountCents))
        }
    }
}
