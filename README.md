# Mis Finanzas

App de finanzas personales para Android que **registra sola tus pagos y transferencias** leyendo las notificaciones de tus apps de banco y billeteras (Nu, Nequi, Banco Falabella, Daviplata, Bancolombia, Mercado Pago, SMS de bancos…), pensada para Colombia.

Todo se guarda **solo en tu celular**: la app no pide permiso de internet.

## Qué hace

- **Registro automático**: cuando llega una notificación como *"Compraste $23.750 en TIENDAS ARA"* o *"Recibiste 12.345,00 en tu cuenta"*, la app saca el monto, si es gasto o ingreso, el comercio o la persona, y lo deja en **Por clasificar**.
- **Clasificar**: eliges la categoría (agrupadas en **Necesidades / Gustos / Ahorro**), el comercio y de qué cuenta o cajita salió la plata.
- **Comercios**: catálogo de ~130 comercios de Colombia (D1, Ara, Oxxo, Éxito, DiDi, InDrive, Rappi, Spotify, Mattelsa…) con buscador, genéricos como *Tienda*, y los que tú crees. Aprende el nombre con que llega cada comercio.
- **Cuentas**: débito (con cajitas, como las de Nu) y crédito (tarjetas, cuánto debes y cupo). Mover dinero entre cuentas o pagar la tarjeta no cuenta como gasto.
- **Duplicados**: si la misma plata llega por dos notificaciones (una transferencia entre tus cuentas, o Google Wallet + el banco), te propone **juntarlas** en una.
- **Recuperación**: si el lector estuvo apagado, al volver revisa las notificaciones que siguen en la barra; nunca registra dos veces la misma.
- **Resumen** del mes con la regla 50/30/20, **copia de seguridad** (exportar/importar JSON), **modo claro y oscuro**.

## Requisitos

- Android 8.0 (API 26) o superior.
- Dar a la app **Acceso a notificaciones** (Ajustes del celular → Notificaciones → Acceso a notificaciones). En Android 13+, si aparece "Ajuste restringido", ve a la información de la app → ⋮ → *Permitir ajustes restringidos*.
- Recomendado: quitarle a la app las restricciones de batería para que el lector no se detenga.

## Compilar

Necesitas JDK 17 y el SDK de Android (compileSdk 35).

```bash
./gradlew testDebugUnitTest   # pruebas del lector de notificaciones, cajitas, saldos y duplicados
./gradlew assembleRelease     # APK optimizado (R8) en app/build/outputs/apk/release/
```

La versión `release` se firma con la llave de depuración para poder instalarla encima de la de pruebas sin perder datos. Si vas a distribuirla, configura tu propia llave de firma.

## Logos de comercios (no incluidos)

Los logos de las marcas son marcas registradas de sus dueños, así que **no están en este repositorio**. Sin ellos la app funciona igual y muestra las iniciales de cada comercio en su color.

Si quieres verlos en tu copia, agrégalos en `app/src/main/assets/logos/` (esa carpeta está en `.gitignore`):

- `<clave>.png` o `<clave>.jpg`: imagen del logo, donde `<clave>` es la del catálogo sin el prefijo `b:` (por ejemplo `d1.png`, `spotify.png`). Ver `data/MerchantCatalog.kt`.
- `brand_icons.json` (opcional): `{ "spotify": "<trazo SVG 24×24>", … }` con trazos de [Simple Icons](https://simpleicons.org).

- `bank_<clave>.png`: logo de un banco, con la clave de `data/BankCatalog.kt` (por ejemplo `bank_nu.png`). Si falta, se usa el ícono de la app del banco si está instalada, o sus iniciales.

Los logos que ya traen su propio fondo de color se listan en `ui/LogoStyle.kt` para que llenen el cuadro; el resto se muestra sobre blanco con margen.

## Estructura

```
app/src/main/java/com/finanzas/app/
├── data/      Room (movimientos, cuentas, comercios), migraciones, copias de seguridad, juntar duplicados
├── notif/     Lector de notificaciones y parser de textos de bancos
└── ui/        Pantallas en Jetpack Compose, tema, animaciones, comercios
```

## Tecnología

Kotlin, Jetpack Compose (Material 3), Room, `NotificationListenerService`. Tipografía [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans) (licencia SIL OFL 1.1, ver `docs/fonts/PlusJakartaSans-OFL.txt`).
