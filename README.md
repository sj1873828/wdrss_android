# wdrss

Lector RSS en español con sincronización WebDAV, vistas de carrusel y material,
portadas, lectura offline y lectura en voz alta (TTS).

Autor: Ángel

## Versión 1.0.3 — editar grupo y leídos al salir por arriba

- Nueva opción **«Editar grupo»** en el menú de tres puntos verticales,
  como «Gestionar Grupos» de wdrss web: lista todos los grupos disponibles
  en el servidor (públicos y privados, estos con candado), marcados los que
  se ven en la pantalla principal, y guarda la selección en `grupos.txt`
  del servidor WebDAV. Si `grupos.txt` existe, la aplicación muestra solo
  los grupos seleccionados, además de Favoritos y Guardar.
- Buscador con las esquinas bien redondeadas, no rectangular.
- Al hacer scroll, un artículo se marca leído (texto grisáceo) solo cuando
  sale por la parte superior de la pantalla. Ya no se marca al aparecer por
  abajo ni al parar el scroll con él visible, para poder leer su título.
  En el carrusel igual: se marca la página que sale, no la que llega.

## Versión 1.0.2 — seguridad e interfaz

- La contraseña WebDAV ya no viene precargada en la aplicación: el campo de
  «Servidor y Rutas» empieza vacío y cada usuario introduce la suya. La
  contraseña guardada por versiones anteriores deja de mostrarse y hay que
  volver a introducirla una vez.
- Cabecera: el menú de tres puntos verticales queda pegado al margen derecho
  y el ojo de artículos leídos/todos va a su izquierda.

## Versión 1.0.1 — optimización

- Fuera dependencias sin uso en el código: Firebase AI, Firebase App Check,
  Retrofit, Moshi, el interceptor de registro de OkHttp, Navigation Compose y
  la vista previa de Compose en la APK. Menos tamaño y ninguna conexión a
  Firebase/Google al arrancar.
- Fuera los plugins de Google Services y Secrets: la clave de Gemini ya no se
  empaqueta; se usa la que Ángel configure en Ajustes.
- APK pequeña: solo `arm64-v8a`, recursos solo en español e inglés, PNG
  comprimidos en release, minificación y reducción de recursos ya activas.
- Reglas R8 estrechadas: ya no se conserva entero Coil ni Jsoup ni todo el
  paquete de datos local, solo modelos y entidades.
- `allowBackup=false`: historial, ajustes y contraseñas no suben a la nube de
  Google con la copia de seguridad de Android.
- Sin clave de publicación en el entorno, la APK release de Actions se firma
  con la clave de depuración para poder instalarla encima.
- Gradle: compilación incremental de Kotlin y R8 en modo completo.

## APK con GitHub Actions

El workflow `.github/workflows/android-apk.yml` compila
`./gradlew assembleRelease` con JDK 17 en cada push a `main` y con el botón
manual **Run workflow**, y sube la APK como artefacto `wdrss-release-apk`
(Actions → ejecución → Artifacts).

## Privacidad

Sin telemetría, sin analítica, sin informes de fallos y sin comprobación de
actualizaciones. La aplicación solo se conecta a lo que Ángel seleccione o
abra: sus feeds RSS, su servidor WebDAV, y los servicios que invoque
expresamente en Ajustes (Gemini, OpenAI compatible, LibreTranslate, Telegram,
ntfy, SSH).

— Ángel
