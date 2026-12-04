# SPIKE — Erizo Punk Android

**Versión 2.0 — mascota chibi punky flotante para Android.**

Spike conserva su diseño original: cresta rosa, púas negras, pendiente, tirita, chaqueta de cuero, pañuelo rojo y botas punk. La versión 2 sustituye el dibujo vectorial de prueba por **18 poses de ilustración**, con transparencia real, empaquetadas en un atlas PNG optimizado (6 × 3, 128 píxeles por frame, 128 colores) para que la mascota no tenga un rectángulo de fondo.

## Instalar la APK en tu Android
1. Abre [Actions → Compilar APK de Spike](https://github.com/rasekes86/SPIKE-ANDROID/actions/workflows/build-android.yml).
2. En la última ejecución correcta, baja el artefacto **Spike-Android-APK**.
3. Extrae `app-debug.apk` de ese ZIP e instálalo en Android.
4. Abre Spike y autoriza **Mostrar sobre otras aplicaciones**.
5. Pulsa **Soltar a Spike**. Puedes detenerlo desde la notificación.

## Funciones
- Se mueve solo y ejecuta pequeños saltos, carreras repentinas y siestas.
- Reacciona a una pulsación y puedes arrastrarlo.
- Cambia automáticamente las imágenes según el estado.
- Ajustes de tamaño y velocidad en la app.
- Servicio en primer plano con notificación y opción de detenerlo.

## Tecnología
Android SDK 35, Kotlin, servicio `WindowManager.TYPE_APPLICATION_OVERLAY`, motor de estados en `SpikeService.kt`, reproductor de sprites en `SpikeView.kt` y atlas en `app/src/main/assets/sprites/spike_atlas.png`. No requiere internet ni recopila datos personales. Mínimo Android 8 (API 26).

## Limitaciones
APK de depuración para pruebas. Algunas pantallas seguras ocultan las superposiciones; los fabricantes pueden detener servicios por ahorro de batería. Las animaciones son secuencias de sprites con física sencilla, no colisiones con elementos de otras apps. No se ha certificado aún mediante pruebas de campo en un dispositivo real.

## Compilación
Automática en GitHub Actions mediante `gradle assembleDebug`. También se puede abrir en Android Studio.
