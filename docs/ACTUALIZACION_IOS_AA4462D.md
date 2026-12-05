# RutaUTP — Android al día con iPhone aa4462d

Fecha: **5 de diciembre de 2026**. Rama de trabajo: `fix/demo-emqx-conexion`.

| Plataforma | Repositorio | Referencia |
|---|---|---|
| iPhone (iOS) | [JDiazD33/RutaUTP](https://github.com/JDiazD33/RutaUTP) | main [aa4462d](https://github.com/JDiazD33/RutaUTP/commit/aa4462d8e3cacd899a287b987936dbbf5fc4f514) |
| Referencia anterior | — | main [1a3ada6](https://github.com/JDiazD33/RutaUTP/commit/1a3ada6c4b0f3e3130484d78c780d39928dd60d2) |

Desde 1a3ada6, iPhone publicó cuatro commits. Los cuatro se adaptaron a Android en las fases 1 a 4. Las fases 5 a 8 revisaron pantalla por pantalla el diseño del Mapa, Rutas, el viaje y la Bienvenida para acercarlo al de iPhone, usando los componentes propios de Android (Compose, Google Maps, TalkBack).

## Fases y commits

| Fase | Commit Android | Qué cambió |
|---|---|---|
| 1 · iOS acd3afd | c113170 | Ajustes, Idioma, Datos personales, Ciudad, Soporte, Sobre nosotros y Notificaciones abren a pantalla completa. |
| 2 · iOS fed6874 | 88f8cc7 | La recomendada cuenta la caminata total (subida + transbordo + destino) con margen de 500 m y empates de 100 m y 120 s. Las tarjetas ya comprobadas se instalan sin volver a consultar caminatas. Una opción que excede el límite se retira con el aviso «La caminata de la opción {0} supera el límite permitido». |
| Corrección | e154b66 | Ajustes y Notificaciones del menú lateral abrían solos los ajustes de Android (y «Micros en el mapa», «Reintentar» y «Sincronizar ahora» se ejecutaban al dibujarse): el `onClick` de `FilaPreferencia` quedó como último parámetro. |
| 3 · iOS a27ac4e | 840bf05 | Si la búsqueda de ruta tarda más de 1 s, un micro pixelado avanza en la ventana de carga. Queda quieto con «Quitar animaciones» y en segundo plano; TalkBack solo lee el aviso. |
| 4 · iOS aa4462d | 84c1c98 | Al instalar una ruta, la cámara se acerca sola a la caminata de subida (sin pasar del zoom de «Mi ubicación»), salvo que la persona haya movido el mapa, abierto una hoja o tocado «Mi ubicación». |
| 5 · Mapa | 9428ce6 | Encabezado, buscador, chips y controles con el estilo de iOS; la barra inferior se oculta con un destino. Tarjeta de ruta como el RouteSummaryPanel: paginador ‹ n/N ›, resumen de línea, minutos, categorías, caminata para subir, avisos y fila fija «Ya subí al micro» · detalles · otras rutas; guía de la ruta con pasos agrupados. |
| 6 · Rutas | accdc36 | Buscador con ejemplo, contador en singular, estados de catálogo vacío / sin resultados / error; detalle con secciones diferidas, pasos con el color de la línea e iconos de iOS. |
| 7 · Viaje | 6336179 | Tarjeta del viaje con la letra sobre el color de marca, aviso de inicio arrastrable y accesible, hoja «Tu viaje» a pantalla completa con ocupación por tarjetas, «Tomar transbordo» y «Finalizar viaje» confirmado dentro de la hoja. |
| 8 · Bienvenida | 201928f | Iconos, textos y etiquetas de iOS; corrige «te sirven»; «Comenzar» con color de marca y solo «Términos de Servicio» abre la hoja legal. |
| 9 · Cierre | este commit | Referencia de paridad en aa4462d, traducciones faltantes de Conexión de transporte, verificación final y esta lista. |

## Diferencias que se mantienen a propósito

- La flecha de volver y los paneles inferiores siguen las convenciones de Android.
- En la tarjeta de ruta, las opciones se cambian con ‹ ›; no se desliza la tarjeta.
- «Ya subí al micro» abre la confirmación de abordaje de Android; en iOS abre directamente la elección de línea.
- El título del detalle de ruta usa el código de transporte de Android, que separa la letra en las líneas «CT-».

## Verificación

Comprobado en este equipo el 5 de diciembre de 2026:

| Comprobación | Resultado |
|---|---|
| `gradlew :app:testDebugUnitTest` | 293 pruebas, 0 fallos (incluye las 4 nuevas de las fases 2 y 4). |
| `gradlew :app:assembleDebug` | APK de depuración generado. |
| `gradlew :app:lintDebug` | 0 errores; 134 avisos y sugerencias, de estilo y dependencias. |
| `python tools/verificar_idiomas.py` | 2168 claves, 0 errores (se añadieron las 2 de Conexión de transporte que faltaban). |
| `python tools/verificar_paridad.py --ios <checkout aa4462d>` | 71 recursos compartidos verificados; `traducciones.json` es idéntico al de iOS. |
| `python tools/verificar_backend_push.py` | Paquete verificado; los cuatro commits de iOS no tocan el backend. |
| `python -m pytest tools/tests` | 45 pruebas, 0 fallos. |

Pendiente de medir en un teléfono:

- `tools/verificar_entrega.py` pide volver a medir el rendimiento: la medición guardada corresponde al código anterior del Mapa (`MapaViewModel.kt` cambió en la fase 2).
- Las capturas de referencia de Guardado y Mapa ya estaban desactualizadas antes de esta actualización. Hay que regenerarlas y revisarlas a mano con `-Pcapturas=true -Pandroid.experimental.enableScreenshotTest=true :app:updateDebugScreenshotTest`.

## Comprobación en un teléfono

No hay teléfono ni emulador conectado a este equipo, así que estas pruebas quedan para hacerlas a mano:

1. **Menú lateral:** Ajustes y Notificaciones abren su hoja a pantalla completa y no abren solos los ajustes del sistema (probar también en Xiaomi). «Micros en el mapa» cambia solo al tocarlo.
2. **Búsqueda lenta:** sin buena señal, buscar un destino lejano; tras 1 s aparece el micro pixelado y se va al llegar la ruta. Con «Quitar animaciones» queda quieto.
3. **Recomendada:** con un destino que tenga varias opciones, la «Recomendada» es la de menos caminata total; ‹ › recorre las opciones y «Comprobando caminatas…» aparece solo la primera vez.
4. **Cámara:** al llegar la ruta, el mapa se acerca a la caminata de subida tras ~1,3 s; si se mueve el mapa o se toca «Mi ubicación» antes, no lo hace.
5. **Tarjeta de ruta:** «Ya subí al micro», detalles (guía con pasos y «¿Ya subiste? Confirma tu línea») y la lista de otras rutas; la X quita la ruta y vuelve la barra inferior.
6. **Rutas:** al tocar el buscador vacío aparece el ejemplo; «1 ruta encontrada» en singular; el detalle muestra el panel 3D y la guía tras abrir.
7. **Viaje:** el aviso de inicio se arrastra y se cierra a los 6 s (con TalkBack no se cierra solo); en «Tu viaje» la ocupación elegida queda marcada al reabrir, «Tomar transbordo» aparece con un itinerario con transbordo y «Finalizar viaje» pide confirmación en la misma hoja.
8. **Bienvenida:** solo «Términos de Servicio» abre la hoja legal; los puntos cambian de página; tema claro y oscuro, texto grande.
9. **TalkBack:** recorrer el Mapa con una ruta, la hoja «Tu viaje» y la Bienvenida y revisar que cada control se lea con su nombre.
