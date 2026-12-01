# Actualización de Android a iOS fc8563a

Referencia objetivo: `main` de iOS `fc8563a7e97a1e68b7a88502a82e7383ccd62636`.
La referencia anterior era `8145276bb6fc72a168cc78119def2727578ec0bb`.
El historial comprobado se conserva como evidencia de aquella versión; la actualización no presupone que sus pruebas o capturas se hayan repetido.

## Fase 1 — Continuidad, conectividad y referencia

En el checkout Android `3ec8f9e` no estaban disponibles los avances descritos anteriormente, por lo que se reconstruyeron sobre esa copia.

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

- `9d517fd`: contrato nuevo de snapshots, motivos, quórum, trazados, informes simulados y recibos. Se ejecutaron 288 pruebas unitarias sin errores antes de que se solicitara dejar de ejecutarlas.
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

## Fase 4 — Negocios y monedero de demostración

- `edc2414`, `4279d2a`, `b0c6dff`: catálogo actualizado, corredor de 180 m, hasta 12 negocios con cupón y ficha común en Mapa, seguimiento y Perfil. El seguimiento usa destinos fijos y sede. Los locales reales de Google se consultan a petición del usuario, con clave configurada y hasta 24 búsquedas acotadas; se muestran como lugares sin promoción.
- `86364f9`, `345065e`: burbujas más grandes, cupón tipo ticket con Code 128, raspado o revelado mediante botón accesible y confeti. El balanceo persistente del marcador de iOS queda pendiente de adaptar al render de bitmaps de Maps Compose.
- `1c6c024`: afiliación Yapo y solicitud Plun de demostración con tres minutos de vigencia, constancia y origen opcional del movimiento. El código QR de cobro propio se retira de Perfil; el lector acepta cámara o galería y usa las mismas confirmaciones de pago simulado.

## Fase 5 — Comunidad, Perfil, Seguridad y accesibilidad

- `206cc2d`, `58fab1b`: las publicaciones de Comunidad se reportan desde una hoja propia. La hoja ofrece seis motivos, detalles opcionales y la opción de ocultar la publicación en el feed, y el reporte se puede retirar. Las fotos se abren en un visor con ampliación por gestos y acciones de TalkBack. La tarjeta ofrece estas acciones en su menú y en el de TalkBack. En Seguridad, «Ayuda cercana» busca comisarías, centros de salud y bomberos en Google Places con la clave configurada en Conexión de transporte; los bomberos también se buscan por texto y se descartan las tiendas de extintores. El punto de subida debe estar a 200 m o menos del recorrido. Cada sección de Seguridad conserva su propio desplazamiento.
- `fc8563a` (Perfil): identidad de muestra común (`CuentaPerfil`) y afiliación según la empresa. Datos personales muestra los datos académicos, escolares o laborales, junto con la sede elegida. En Ajustes, «Seleccionar empresa» abre las empresas y, después, sus sedes; si una empresa no tiene sedes, se puede seleccionar sin sede. En Guardado, en los accesos de Seguridad y en los recordatorios, la sede va primero y se resuelve al leer, sin reescribir los favoritos. Un lugar guardado se abre en un mapa a pantalla completa, con tipo de mapa, mi ubicación, «Cómo llegar» y «Transporte cercano». Mis cupones pasa a ser una fila que abre la colección.
- `2623a83`: respaldos manuales (`RespaldoDatos`) que se pueden crear, importar, restaurar por categorías, exportar y eliminar. Solo se restauran las claves del catálogo y con el tipo esperado. Antes de restaurar se guarda una copia automática. Las copias de sección anteriores también se leen. iOS comparte la copia; Android la exporta al almacenamiento elegido.
- `f3e15a8`: el número elegido en la agenda se normaliza (otros dígitos, marcas invisibles y extensiones). Un contacto nuevo reemplaza el parentesco y el número alternativo, y se pide el nombre si falta.
- `18cbd39`: la ayuda de TalkBack añade la sección «En RutaUTP».

Revisión de las fases anteriores: el catálogo de negocios v7 dejaba 43 textos sin traducción, entre promociones con emoji y horarios. Se añadieron al complemento Android y `verificar_idiomas.py` queda sin errores. El balanceo de las burbujas sigue pendiente: se propone rotar el marcador de Maps Compose desde su base, en lugar de redibujar el mapa de bits.

Validación de la fase: compilación y pruebas pendientes para la ejecución final.

## Fase 6 — Modelos 3D

- `1106f27`: Rutas precarga los seis modelos al entrar, empezando por la variante elegida (`PrecargaTransportes3D`). Cada malla se lee una vez por sesión, con lectura en búfer (`CatalogoModelos3D`), y cada visor solo la pinta con su línea. En el detalle de una línea el visor se prepara al terminar la entrada, sin esperar a que el panel se vea, y queda en pausa fuera de la pantalla. «Cargando modelo…» aparece solo si la carga pasa de 400 ms.
- Diferencia aceptada: iOS reutiliza la vista de RealityKit entre líneas porque arrancar su motor es lo más costoso. En Android cada visor crea su propia `GLSurfaceView`, que se crea rápido; lo que se reutiliza es el modelo ya leído.
- `fc8563a` (3D): los USDZ cambian de bytes pero no de contenido, así que no hay cambios en Android.

Validación de la fase: compilación, pruebas y comprobación en un teléfono pendientes para la ejecución final.

## Cierre de la actualización

Los 41 commits de iOS entre `8145276` y `fc8563a` quedan asignados y adaptados en las fases 1 a 6. Los que corresponden al backend compartido se registran en la fase 2. Queda pendiente el balanceo de las burbujas de negocios (fase 4).
