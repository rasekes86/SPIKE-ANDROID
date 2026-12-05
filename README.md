# SPIKE 5.0 — personaje articulado

Nueva implementación del erizo punk **con animación por articulaciones**, no un reproductor de sprites. La cabeza, orejas, cresta, cara, pañuelo, cuerpo, brazos y piernas se construyen como piezas vectoriales, organizadas en torno a pivotes de articulación.

## Qué ha cambiado

- **Nuevo `SpikeRigView.kt`**: dibujo de Spike por capas y transformaciones independientes. Brazos y patas tienen ángulos distintos por estado; cabeza y cuerpo pueden girar por separado.
- Animaciones de andar, trepar, elevar brazos, caer, aterrizar, saludar, enfadarse, dormir, agacharse y reaccionar.
- Interpolación suave de las articulaciones, respiración en reposo y deformaciones elásticas.
- El motor `SpikePhysics.kt` de la v4 se mantiene, con contacto en los bordes físicos de pantalla.
- Menú flotante de pulsación larga para **Ocultar** y **Cerrar**, además de notificación con ambas opciones.
- No se añaden permisos de accesibilidad.

## Limitaciones importantes

Este primer rig está **dibujado en Kotlin/Canvas**: no es un archivo nativo de Rive ni Spine. El personaje está articulado en código, pero es una nueva interpretación vectorial de Spike y necesita inspección visual real para calibrar proporciones y calidad. Los atlas PNG de las versiones anteriores se conservan en el repositorio para referencia, pero la superposición de la v5 emplea el rig vectorial.

No se puede garantizar que la animación se vea perfecta en todos los dispositivos basándose únicamente en una compilación correcta.

## APK

[Acciones de GitHub](https://github.com/rasekes86/SPIKE-ANDROID/actions/workflows/build-android.yml): descargar el artefacto `Spike-Android-APK` de una ejecución correcta, descomprimir `app-debug.apk` e instalarlo.

## Tests

GitHub Actions ejecuta `gradle testDebugUnitTest` y `gradle assembleDebug`. Incluye tests para límites de pantalla, caída, trepada y escondites.
