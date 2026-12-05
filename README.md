# SPIKE 3.2 — movimiento natural y animaciones verificables

Esta revisión corrige el movimiento artificial de la versión 3.1. Conserva el atlas original de 18 poses y las 32 poses extra de Vida Propia, pero elimina las barras de pared **dibujadas dentro de los fotogramas**. El borde de referencia ahora es el lateral real de la pantalla.

## Cambios

- Spike **se desplaza hasta el lateral** antes de iniciar la escalada o esconderse; no se teletransporta al borde.
- La escalada mantiene la posición horizontal fija sobre el borde real, con velocidad vertical y salida de salto.
- Al esconderse se oculta parcialmente en el límite del dispositivo y vuelve a aparecer.
- La máquina de estados diferencia salto ascendente (JUMP), caída (FALL) y aterrizaje (LAND), con fotogramas y duración propios.
- Si arrastras a Spike y lo sueltas, retoma la gravedad desde ese punto.
- Añadidos botones de prueba para trepar, saltar, caer, esconderse, enfadarse y celebrar la carga. Están en la pantalla principal para poder comprobar cada animación.
- Sin permisos de accesibilidad y sin inspección de otras aplicaciones.

## Compilación

El atlas optimizado se almacena como `app/src/main/assets/sprites/spike_v31_atlas.png.b64`. GitHub Actions lo convierte a PNG **antes** de compilar. El asset original `spike_atlas.png` no se modifica.

En [Actions](https://github.com/rasekes86/SPIKE-ANDROID/actions/workflows/build-android.yml), elige la última ejecución correcta, entra en **Artifacts → Spike-Android-APK**, descomprime el ZIP e instala `app-debug.apk` en Android.

## Limitaciones

La app simula físicas contra los bordes de la pantalla, no sabe dónde están los iconos de otras aplicaciones. Sigue siendo necesario probar las transiciones en un dispositivo real, especialmente con gestos de navegación, distintas orientaciones y ahorro de batería.
