# Actualización de Android a iOS fc8563a

Referencia objetivo: `main` de iOS `fc8563a7e97a1e68b7a88502a82e7383ccd62636`.
La referencia anterior era `8145276bb6fc72a168cc78119def2727578ec0bb`.
El historial comprobado se conserva como evidencia de aquella versión; la actualización no presupone que sus pruebas o capturas se hayan repetido.

## Fase 1 — Continuidad, conectividad y referencia

En el checkout Android `84e2d47` no estaban disponibles los avances descritos anteriormente, por lo que se reconstruyeron sobre esa copia.

| Commit iOS | Adaptación Android |
|---|---|
| `e4eb89b` | Catálogo compartido de 2553 entradas, complemento propio y conservación de textos Android de versiones anteriores. |
| `1fa4228` | Orientación vertical de MainActivity (las pantallas grandes pueden permitir rotación según las reglas de Android). |
| `5a73c56` | Segundo consentimiento opcional, servicio de ubicación en primer plano con notificación durante un viaje y lectura fresca para centrar el mapa. |
| `f772150` | Monitor de red, modo manual persistido, detalle en Perfil y estimación de caminatas sin esperar al servicio web. Avisos de transición para TalkBack. |
| `1cd59d6` | Búsqueda de destinos entre lugares guardados y paraderos locales, también al iniciar la búsqueda con el teclado. |
| `e0072fe` | Sin cambio de código: el tema se resuelve en la raíz de Compose y se conserva mediante TemaStore. |

La contribución en segundo plano requiere la preferencia específica, la contribución activa, permiso de ubicación, notificaciones disponibles y un viaje declarado o detectado. Se termina al acabar el viaje o quitar el consentimiento. Android no solicita permiso de ubicación permanente.

Los recursos compartidos de sedes y negocios también se sincronizan aquí para fijar la misma referencia de datos; sus cambios de interfaz se implementan en las fases 4 y 5.

Validación de la fase: pendiente de ejecución por indicación del equipo.

## Fase 2 — Cambios de ruta

- `912a79c`: contrato nuevo de snapshots, motivos, quórum, trazados, informes simulados y recibos. Se ejecutaron 288 pruebas unitarias sin errores antes de que se solicitara dejar de ejecutarlas.
- `fc0cdc1`, `5438b8c`, `4f8d491`, `fd8bfce`: canal común, avisos sobre el mapa, agrupación por motivo y lugar, selección resaltada durante dos minutos, ficha y reporte del tramo con vía alternativa y grabación voluntaria del desvío durante el viaje.
- `67dfb16`: recorrido vigente, retiro de paraderos afectados, planificación y navegación actualizadas; prioridad de opciones de caminata razonable y radio ampliado de búsqueda.
- `b198501`, `8edac6e`, `d0e6dc4`, `008214c`, `5ec995c`, `0fe613d`, `3612454`, `cbddc0b`, `4ceec1a`: el simulador y la aplicación de quórum, ocupación, presupuestos y sesiones pertenecen al backend compartido en `fc8563a`. El contrato de posición y del control de simulación ya se consume en Android; el receptor permite posiciones sobre desvíos y aplica el recorrido vigente al cálculo del ETA. Los límites de 25 micros, 30 000 mensajes al día y sesiones de presentación de hasta 15 min se aplican en el servidor, por lo que no se duplica su configuración en el cliente.
- `0e682c3`: integración FCM actualizada a `fc8563a`, permite las nuevas vigencias y conserva los textos APNs actualizados. La publicación de avisos excluye incidencias simuladas, tráfico y choques en el backend común.

El nuevo backend se toma del commit fijado de iOS mediante `tools/preparar_backend_push.py`; no se inicia un simulador ni se conecta al broker para esta adaptación. Firebase y la validación real de alertas continuarán pendientes hasta disponer de un servidor de prueba y del proyecto Firebase.

## Fase 3 — Mapa y navegación

- `b9fffe9`: máximo de 25 micros; tarjetas compactas de 228 dp de ancho y altura adaptable, panel sin contador, estado de frescura neutro.
- `b9ae51b`: resumen de opciones con navegación entre tarjetas, detalles separados, encuadre adaptado a Google Maps.
- `3739cf8`, `c807f7c`: ficha con insignia de la línea, llegada y ocupación, cierre accesible y acciones para centrar el micro y consultar su ruta; texto desplazable y controles del mapa ocultos durante la ficha.
- `2fc25f3`: tira de giros original del micro 3D actualizada.
- `334d7d9`: hoja independiente de búsqueda, lugares guardados, recientes persistidos y búsqueda local si se pierde la conexión.
- `7b5acfe`: elección del paradero de bajada, avisos al pasarlo o retirarse del recorrido, pantalla encendida y confirmación al terminar.
- `fc8563a` (Mapa): leyenda de marcadores, controles, recorrido y avisos.

## Fases siguientes

4. Negocios, cupones y monedero de demostración.
5. Comunidad, perfil, seguridad y accesibilidad.
6. Precarga 3D y cierre de actualización.
