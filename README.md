# SPIKE 4.0 — Vida Propia

**Nueva arquitectura física y controles de cierre integrados.**

Mantiene el personaje punk original y sus atlas de sprites (18 + 32 poses), pero sustituye el movimiento aleatorio libre por un controlador determinista en `SpikePhysics.kt`. Las transiciones caminan físicamente hasta los bordes; no inventan líneas o paredes en mitad de la pantalla.

## Movimiento y visuales

- Caminar, acercarse, agarrarse, trepar, colgarse, saltar, caer, aterrizar, esconderse y asomarse.
- Los límites vienen de `WindowManager.currentWindowMetrics.bounds`.
- Tiempo de simulación regularizado y gravedad independiente de los FPS.
- Pequeñas deformaciones procedurales tipo squash & stretch, inclinación al caer y respiración sin generar PNG nuevos.
- Comportamiento Travieso, reacciones al tacto, batería y carga.
- Las poses originales se mantienen; todavía **no** existe un personaje esquelético/rig completo: ese trabajo artístico sigue siendo distinto del nuevo motor físico.

## Cerrar u ocultar sin abrir la aplicación

**Mantén pulsado a Spike ~650 ms** para abrir el menú flotante: Volver, Ocultar Spike, Cerrar Spike.

La notificación Android también permite ocultar/mostrar y cerrar en cualquier momento. Ocultar retira la superposición pero conserva el servicio y la opción de mostrar; cerrar detiene el servicio.

## Privacidad y límites

No hay servicios de accesibilidad ni captura de pantalla. Android puede restringir las superposiciones en pantallas protegidas o con gestos del sistema. Algunas configuraciones de fabricantes de móviles limitan procesos en segundo plano.

## Tests y APK

GitHub Actions ejecuta `testDebugUnitTest` y `assembleDebug`. Descarga el archivo `app-debug.apk` en la ejecución de GitHub Actions que termine correctamente.

**Pendiente de validar con pruebas físicas en un móvil:** sensación de movimiento, bordes y menú táctil.
