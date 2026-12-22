# ASO · All Social in One

Todas tus redes y apps en un solo lugar, con pestañas de colores.

Este repositorio trae dos cosas:

| Carpeta | Qué es |
|---|---|
| `app/` + archivos Gradle | **App Android base (v0.2)**: pestañas con color e icono, editor de apps, vista escritorio (enlaces `www.`) o móvil (`m.`), vuelve a la última pestaña, descargas, abre enlaces de otras apps. |
| `docs/index.html` | **Prototipo en HTML** con todo lo que se quiere llegar a construir (Pro, espacios, código de acceso, notas, bandeja…). |

> Estado: la app Android es la **base real** (WebView). Las funciones avanzadas del prototipo se irán portando por etapas (ver "Hoja de ruta"). Esta versión no se compiló en el entorno donde se escribió; si la primera compilación falla, copia el error del log de Actions y se corrige.

---

## 1. Subir el proyecto a GitHub

1. Crea un repositorio vacío en github.com (botón **New**), por ejemplo `aso`.
2. Sube **todo el contenido** de esta carpeta (incluida la carpeta oculta `.github`).

**Desde un computador (lo más fácil):** abre el repositorio vacío, **Add file → Upload files** y arrastra todo el contenido de la carpeta descomprimida. Confirma con **Commit changes**.

**Con git (PC o Termux en el celular):**

```bash
cd ASO
git init
git add .
git commit -m "ASO v0.2"
git branch -M main
git remote add origin https://github.com/TU_USUARIO/aso.git
git push -u origin main
```
(GitHub pide un *token personal* como contraseña: Settings → Developer settings → Personal access tokens.)

**Solo con el celular y sin Termux:** crea los archivos uno por uno con **Add file → Create new file**. Lo mínimo para compilar es `.github/workflows/build-apk.yml` y el resto del proyecto; por eso conviene usar un PC o Termux.

## 2. Crear el APK en la nube (sin instalar nada)

1. En el repositorio, abre la pestaña **Actions**.
2. Elige **Build APK** → **Run workflow** (también corre solo con cada `push` a `main`).
3. Espera a que termine (punto verde ✅). Si sale ❌, abre el paso que falló y copia el error.
4. Entra a la ejecución y, abajo en **Artifacts**, descarga **ASO-debug-apk** (es un .zip).
5. Descomprímelo: dentro está `app-debug.apk`.
6. En el celular: abre el APK y permite **instalar apps de este origen** cuando Android lo pida.

Es un APK de **depuración**: sirve para probar en tu celular. Para Play Store se usa el release firmado (sección 4).

## 3. Crear el APK en el computador (Android Studio)

1. Instala Android Studio y abre esta carpeta.
2. Espera la sincronización de Gradle (usa Gradle 8.13 y JDK 17).
3. **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. El archivo queda en `app/build/outputs/apk/debug/app-debug.apk`.

## 4. Preparar la subida a Play Store

**Antes de nada**
- Cambia el identificador `com.aso.app` (en `app/build.gradle.kts`: `namespace` y `applicationId`, y la carpeta `java/com/aso/app`) por uno tuyo, por ejemplo `com.tunombre.aso`. **No se puede cambiar después de publicar.**
- La app ya apunta a **API 36** y es la exigida para apps nuevas.

**Firma (una sola vez)**
```bash
keytool -genkeypair -v -keystore aso.jks -alias aso -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 aso.jks     # copia el resultado
```
Guarda `aso.jks` y sus contraseñas en un lugar seguro (nunca lo subas al repositorio; `.gitignore` ya lo evita).

En GitHub: **Settings → Secrets and variables → Actions → New repository secret**, crea:
`KEYSTORE_BASE64` (lo copiado), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`aso`) y `KEY_PASSWORD`.

**Generar el paquete**
Actions → **Release firmado** → Run workflow → descarga **ASO-release**: trae `app-release.aab` (el que se sube a Play) y un APK firmado.

**En Play Console**
1. Cuenta de desarrollador (pago único) y verificación de identidad.
2. Crea la app y sube el `.aab` a **Pruebas cerradas**. Las cuentas personales nuevas necesitan 12 testers durante 14 días seguidos antes de pedir producción.
3. Completa la ficha (nombre, descripciones, icono 512 px, gráfico 1024×500, capturas) y la **política de privacidad** pública (hay una plantilla en `PRIVACY_POLICY.md`).
4. Completa los formularios: seguridad de los datos, clasificación de contenido, público objetivo y anuncios.
5. Para la suscripción Pro: crea el producto en **Monetizar → Suscripciones** (planes mensual y anual, prueba de 7 días) e integra la **Play Billing Library 8 o superior**.

**Riesgos de política a cuidar**
- Una app que solo muestra sitios ajenos puede rechazarse como "WebView spam". Por eso conviene que ASO aporte funciones propias (espacios, bienestar digital, bandeja, notas).
- No uses logos ni nombres de marcas en la ficha de la tienda.
- Quita de la versión de Play la instalación de `.apk` (permiso restringido).
- Si usas lectura de notificaciones (bandeja), Google pide una declaración del permiso.

## 5. Ver el prototipo HTML en GitHub Pages

Settings → **Pages** → *Deploy from a branch* → rama `main`, carpeta `/docs`. A los minutos tendrás un enlace público que también puedes abrir en el celular.

## 6. Hoja de ruta (de prototipo a app)

- [x] Pestañas con color e icono, editor de apps, orden y quitar
- [x] Vista escritorio (`www.`) o móvil (`m.`) · última pestaña recordada · descargas · abrir enlaces de otras apps
- [ ] Tema claro/oscuro y paletas de color
- [ ] Búsqueda universal y enviar enlaces entre pestañas
- [ ] Código de acceso con frases
- [ ] Notas de voz y capturas
- [ ] Bandeja unificada (Acceso a notificaciones) y menú por pestaña
- [ ] ASO Pro: espacios, temas, bienestar digital (Play Billing)

## Notas
- Cada sitio decide qué permite en una WebView (inicio de sesión, reproducción protegida de Spotify, subida de archivos…). Esas partes se prueban y ajustan sobre el celular.
- Los tiempos de compilación y versiones de herramientas pueden cambiar; el proyecto usa Android Gradle Plugin 8.13, Gradle 8.13 y JDK 17.
