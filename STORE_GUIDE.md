# Tienda (marketplace) de Social Swingers

Guía en español para José, el dueño de la app. La tienda ya está programada
en la rama `store/marketplace-comision`. No está publicada ni cobrando de
verdad todavía: falta conectar el cobro y subir el APK (ver abajo).

## 1. Cómo funciona la tienda

Otros vendedores publican productos dentro de la app y José se queda una
comisión. Además, José también vende sus propios productos y de esos se
queda el 100%.

| Producto | Comisión para José | Para el vendedor |
|---|---|---|
| De otro vendedor | 20% | 80% |
| Del dueño (José) | 0% | 100% para José |

Ejemplo con una venta de $100.00 MXN (10_000 centavos):

- Tercero: comisión $20.00, vendedor $80.00.
- Dueño: comisión $0.00, José $100.00.

Los precios se guardan en centavos como `Long` para no perder dinero con
errores de punto flotante. La comisión se cambia en un solo lugar:
`app/src/main/java/com/example/data/store/StoreConfig.kt`,
`COMMISSION_RATE = 0.20`.

El reparto lo calcula `StoreConfig.splitSale(totalCents, isOwnerProduct)`:
la comisión se redondea con `Math.round()` y el vendedor recibe
`total - comisión`, así la suma siempre cuadra.

### Qué hay en la tienda

- **Catálogo** (`StoreScreen.kt`): buscador, filtro por categoría, tarjetas
  de producto con precio, vendedor y si es del dueño o de un tercero.
- **Detalle y carrito**: cantidad, total y pago. El carrito es en memoria;
  al pagar se crea un pedido por producto en Firestore.
- **Panel del vendedor** (`SellerDashboardScreen.kt`): registrarse como
  vendedor, publicar producto (título, descripción, precio en pesos, stock,
  categoría, casilla "Es producto del dueño"), activar / pausar productos,
  y ver las ventas separadas en dos listas: "Mis ventas como vendedor"
  (terceros) y "Mis ventas como dueño". También muestra: ventas totales,
  comisión pagada a José y ganancia del vendedor.
- **Solo para mayores de 18 años y solo productos legales.**

### Archivos nuevos (rama `store/marketplace-comision`)

- `app/src/main/java/com/example/data/store/StoreConfig.kt` — comisión,
  moneda (MXN), categorías, formato de precios, placeholder de Stripe.
- `app/src/main/java/com/example/data/store/StoreModels.kt` — `StoreProduct`
  (con `sellerType` OWNER / THIRD_PARTY y `isOwnerProduct`), `StoreOrder`,
  `StoreSeller`, `StorePayout`, `CartItem`.
- `app/src/main/java/com/example/data/store/StoreRepository.kt` — Firestore.
- `app/src/main/java/com/example/data/store/Checkout.kt` — cobro.
- `app/src/main/java/com/example/ui/screens/StoreViewModel.kt` — catálogo,
  carrito, pago, publicación y totales del vendedor.
- `app/src/main/java/com/example/ui/screens/StoreScreen.kt` — catálogo.
- `app/src/main/java/com/example/ui/screens/SellerDashboardScreen.kt` — panel.
- `STORE_GUIDE.md` — esta guía.
- `firestore.store.rules.example` — reglas de Firestore para la tienda.

### Colecciones de Firestore

- `store_products`: id, sellerId, sellerName, title, description,
  priceCents, currency, category, imageUrl, stock, active, sellerType,
  isOwnerProduct, createdAt.
- `store_orders`: id, buyerId, sellerId, sellerType, productId, productTitle,
  quantity, totalCents, commissionCents, sellerAmountCents, currency,
  status (pending / paid / shipped / delivered / cancelled), createdAt.
- `store_sellers`: documento = uid, displayName, sellerType,
  payoutAccountStatus (NOT_CONNECTED / PENDING / CONNECTED),
  totalSalesCents, totalCommissionCents, totalOwnerSalesCents.
- `store_payouts`: id, sellerId, amountCents, currency, status, createdAt.

## 2. Cómo vende un vendedor (tercero)

1. Entra a la tienda, toca **Vender** y se registra con su nombre para mostrar.
2. Publica su producto con título, descripción, precio en pesos, stock
   y categoría. La casilla "Es producto del dueño" queda apagada.
3. Su producto aparece en el catálogo. Cuando alguien compra, se crea un
   pedido con la comisión ya calculada (20% para José).
4. Para recibir su 80% debe conectar su cuenta de cobro en Stripe Connect
   (ver sección 4). Sin eso, el dinero no se le puede pagar.

## 3. Cómo vende José sus propios productos

1. En el panel del vendedor, regístrate con la casilla
   "Soy José, el dueño de la app" (o publica con la casilla
   "Es producto del dueño").
2. Esos productos llevan `sellerId = "owner"` y `sellerType = OWNER`.
3. En el catálogo se ven como "Del dueño • Sin comisión" y en el panel
   aparecen en "Mis ventas como dueño": comisión 0%, 100% para José.
4. El cobro de esos productos también pasa por Stripe Connect, a la cuenta
   de José.

## 4. Cómo conectar el cobro (Stripe Connect) — lo tiene que hacer José

El cobro real NO funciona solo con el código de esta rama. Por defecto la
app usa `DemoCheckout`, que simula un pago exitoso sin cobrar nada.

**No pidas ni guardes CLABE, número de cuenta ni claves por chat, en el
código ni en archivos.** El banco se pone SOLO en la página segura de
Stripe Connect, nunca en la app.

Pasos:

1. Crea tu cuenta en Stripe (stripe.com) con tus datos fiscales.
2. Activa **Stripe Connect** en el panel de Stripe.
3. En la página segura de Stripe, conecta tu banco (ahí pones tu CLABE
   de Bancomer / BBVA, solo ahí, nunca por chat).
4. Copia tu ID de cuenta Connect (empieza con `acct_`). Ese ID NO va en
   el código subido a GitHub: va en tu backend / variables seguras.
   En `StoreConfig.kt` solo quedó el placeholder
   `acct_TU_CUENTA_DE_STRIPE_CONNECT` para saber dónde va.
5. Con un backend (o Cloud Functions) crea el PaymentIntent y reparte el
   pago con `application_fee_amount` = comisión de José. Sin backend,
   la comisión solo queda registrada en el pedido, no cobrada aparte.
6. Cambia el `CheckoutProvider` en `StoreViewModel` de `DemoCheckout`
   a tu implementación de Stripe (ver `Checkout.kt`, clase
   `StripeConnectCheckoutProvider`, que hoy devuelve un error a propósito).

Los vendedores terceros hacen lo mismo con su propia cuenta Connect para
recibir su 80%.

### Google Play Billing (solo si se publica en Google Play)

- Crea los productos en Google Play Console.
- Agrega la librería de Play Billing en `app/build.gradle.kts`.
- En `Checkout.kt` está el placeholder `PlayBillingCheckoutProvider`.
- En APKPure / GitHub Releases, Play Billing NO aplica.

## 5. Cómo probar la tienda con DemoCheckout

1. Haz merge de la rama (ver sección 7) y compila la app en Android Studio.
2. Entra con un usuario, abre la Tienda, publica un producto de prueba
   (precio bajo, por ejemplo $10.00).
3. Con otro usuario (o el mismo), agrégalo al carrito y paga.
4. El pago es simulado: verás "Pago exitoso. Referencia: demo_..." y el
   pedido quedará como PAGADO en Firestore, con su comisión calculada.
5. Revisa en Firebase Console las colecciones `store_products` y
   `store_orders` para confirmar el reparto.

## 6. Reglas de Firestore para la tienda

NO se sobrescribió `firestore.rules`. El archivo
`firestore.store.rules.example` trae las reglas exactas para agregar:

- Cualquiera autenticado puede leer productos activos.
- Solo el vendedor dueño del producto puede crearlo / editarlo, y solo
  con su propio `sellerId`.
- Un pedido solo lo crea el comprador autenticado.
- Un pedido solo lo leen el comprador, el vendedor y José (dueño).
- Los campos de comisión se calculan en el cliente al crear el pedido.

**Advertencia honesta:** las reglas solas no impiden que un cliente
modificado mienta en la comisión. La validación real necesita Cloud
Functions o un backend que recalcule el reparto antes de cobrar. Eso
queda fuera de esta entrega y es el siguiente paso antes de cobrar de
verdad.

## 7. Integrar la pestaña Tienda (parche exacto, no aplicado a propósito)

La tienda está completa, pero NO se editó `MainActivity.kt`,
`BottomNavBar.kt` ni `SocialViewModel.kt` en esta rama. Motivo: esos
archivos hoy están duplicados y revueltos (gran parte de la app solo
existe como archivos sueltos en la raíz del repo, no bajo `app/src`,
y el manifiesto apunta a una `MainActivity` que no coincide). Editarlos
a ciegas podía romper la app. Cuando se limpie esa estructura, aplica
este parche, que es corto y exacto:

**a) En `SocialViewModel.kt`, enum `NavigationTab`:**

```kotlin
enum class NavigationTab {
    FEED,
    EVENTS,
    GROUPS,
    MESSAGES,
    PROFILE,
    STORE
}
```

**b) En `BottomNavBar.kt`, agrega el ítem Tienda** (importa
`Icons.Filled.Store` e `Icons.Outlined.Store`):

```kotlin
NavItem(
    tab = NavigationTab.STORE,
    label = "Tienda",
    selectedIcon = Icons.Filled.Store,
    unselectedIcon = Icons.Outlined.Store
),
```

**c) En `app/src/main/java/com/example/MainActivity.kt`:**

```kotlin
import com.example.ui.screens.SellerDashboardScreen
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.StoreViewModel
```

Dentro de `SwingersSocialApp`, junto a los demás estados:

```kotlin
val storeViewModel = remember { StoreViewModel() }
var showSellerDashboard by remember { mutableStateOf(false) }
```

Y en el `when (currentTab)`, agrega:

```kotlin
NavigationTab.STORE -> {
    if (showSellerDashboard) {
        SellerDashboardScreen(
            viewModel = storeViewModel,
            onBack = { showSellerDashboard = false }
        )
    } else {
        StoreScreen(
            viewModel = storeViewModel,
            onOpenSellerDashboard = {
                storeViewModel.loadSellerData()
                showSellerDashboard = true
            }
        )
    }
}
```

## 8. Publicar el APK gratis — APKPure es el destino elegido

### APKPure (gratis)

1. Crea una cuenta gratis en **developer.apkpure.com** (APKPure Developer
   Console) con el correo de José.
2. Toca **Add Application** (o **New App**).
3. Pon el package name exacto: `com.aistudio.swingersfb.kx7a9`
   (es el `applicationId` de `app/build.gradle.kts`, versión 1.0,
   versionCode 1).
4. Sube el icono en 512x512 px, capturas de pantalla de la app, una
   descripción en español, la categoría (por ejemplo Social / Compras)
   y la política de privacidad (obligatoria; la app es para mayores
   de 18 años, dilo claro).
5. Ve a **Manage Versions** y sube el APK (o XAPK) release firmado.
   El APK lo genera el workflow `.github/workflows/build-apk.yml`
   en GitHub Actions, en cada push a `main`.
6. Envía a revisión. La revisión de APKPure suele tardar **24 a 48 horas**.
7. Cuando la aprueben, la app aparece en APKPure y cualquiera la puede
   instalar gratis desde ahí.

### Otras formas gratis de repartir el APK

- **GitHub Releases:** el workflow de `build-apk.yml` ya genera el APK;
  súbelo como Release en GitHub y comparte el enlace.
- **Firebase App Distribution:** reparte el APK a probadores por correo,
  gratis para pruebas.
- **Aptoide:** parecido a APKPure, cuenta de desarrollador gratuita.

### Google Play NO es gratis

Google Play cobra **25 dólares una sola vez** por la cuenta de
desarrollador, y además es muy estricto con apps para adultos: una app
de citas / contenido para mayores de 18 puede ser rechazada o retirada.
APKPure y las demás tiendas gratuitas **no manejan los pagos**: el cobro
sigue siendo por Stripe Connect, como se explica en la sección 4.

## 9. Qué sigue haciendo falta (no está en esta entrega)

- [ ] Limpiar la estructura duplicada (archivos sueltos en la raíz vs
  `app/src`) y aplicar el parche de la sección 7.
- [ ] Conseguir el `gradlew` que falta y arreglar la firma release para
  que `build-apk.yml` genere el APK firmado.
- [ ] Sacar el `google-services.json` real del repo (hoy está subido).
- [ ] Conectar Stripe Connect de José (sección 4) y cambiar DemoCheckout
  por el cobro real, con backend / Cloud Functions que valide la comisión.
- [ ] Hacer merge de la rama `store/marketplace-comision` a `main`
  (Pull Request en GitHub, revisar y fusionar).
- [ ] Subir el APK a APKPure con la guía de la sección 8.
- [ ] Probar el flujo completo: publicar, comprar, ver el pedido y el
  reparto en Firestore.

El APK **no** está construido ni publicado con esta entrega. La tienda
está programada y lista para probar con DemoCheckout.
