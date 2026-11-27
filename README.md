# Social Swingers — Firebase Edition

Versión ampliada de la aplicación Android con:

- Registro e inicio de sesión con Firebase Authentication (correo/contraseña).
- Perfiles reales almacenados en Cloud Firestore.
- Foto de perfil subida a Firebase Storage.
- Descubrimiento de perfiles registrados.
- Chat privado en tiempo real con Cloud Firestore.
- Persistencia local Room para el contenido existente.
- Control 18+ y modo discreto.

## Tienda (marketplace)

La app tiene tienda en la rama `store/marketplace-comision`. Lee `STORE_GUIDE.md`.

- Otros venden y José se queda el 20% de comisión; el vendedor se queda el 80%.
- Los productos del dueño (José) no pagan comisión: el 100% es para José.
- El cobro real es por Stripe Connect, en su página segura. Por defecto la app usa DemoCheckout (simulado, no cobra).
- Publicación elegida: APKPure (gratis). Google Play no es gratis (25 dólares) y es estricto con apps para adultos.

## Antes de compilar
Lee `FIREBASE_SETUP.md`. Debes crear tu proyecto Firebase y colocar el archivo real `app/google-services.json`.

El proyecto usa `applicationId = com.aistudio.swingersfb.kx7a9`, por lo que la app Android de Firebase debe registrarse con ese package name.
