# SPIKE 3.1 — Vida Propia (modo Travieso)

Mascota flotante Android en Kotlin, con el **atlas original de Spike v2** intacto: cresta rosa, chaqueta punk, tirita, pañuelo rojo y 18 poses.

## Novedades v3.1
- **32 poses nuevas** ilustradas para trepar, esconderse, cansancio, enfado, carga y aterrizaje. Se mantiene el atlas original de 18 poses de la v2.
- El atlas adicional se almacena en GitHub como texto Base64 y se reconstruye a PNG antes de compilar en GitHub Actions (archivo `app/src/main/assets/sprites/spike_v31_atlas.png.b64`). Para compilar localmente, decodifica ese archivo como `spike_v31_atlas.png` dentro de la misma carpeta.

## Motor de Vida Propia v3
- Física local con gravedad, velocidad, saltos y rebotes en bordes.
- Paseos autónomos, exploración, escalada simulada por bordes y escondites laterales.
- Estados de ánimo internos: curioso, feliz, travieso, molesto, cansado y cargado.
- Reacciones al tacto: toque normal, tres toques rápidos (se enfada), pulsación larga (se alegra), y arrastre.
- Batería baja (<=15%): prioriza el descanso; al conectar el cargador celebra y aumenta su actividad.
- Perfil **Travieso** integrado como personalidad predeterminada.
- Conserva las opciones de tamaño, velocidad y la notificación de detención.

## Instalación
Abre [GitHub Actions](https://github.com/rasekes86/SPIKE-ANDROID/actions/workflows/build-android.yml), selecciona la última compilación correcta, descarga `Spike-Android-APK`, extrae `app-debug.apk` e instálala. Permite mostrar sobre otras aplicaciones y pulsa «Soltar a Spike».

## Privacidad y límites
No utiliza servicios de accesibilidad, ni accede al contenido de otras aplicaciones o a tus notificaciones. Solo usa la superposición autorizada y eventos generales de batería/carga. Los «bordes» corresponden a los límites aproximados de pantalla, no detecta iconos ni botones reales. La interacción táctil solo funciona dentro del área flotante de Spike.

## Tecnología
Android SDK 35, Kotlin, servicio `WindowManager.TYPE_APPLICATION_OVERLAY`, motor de comportamiento en `SpikeService.kt`, atlas original en `app/src/main/assets/sprites/spike_atlas.png`. Versión mínima Android 8 (API 26). APK de depuración para pruebas. La duración del servicio puede verse afectada por restricciones de batería del fabricante.
