# Comparación de los 41 commits de iOS con Android

Fecha: **30 de noviembre de 2026** (hora de Perú). Primer paso de la fase 1 de
[PENDIENTES_PARIDAD_IOS_2026-11-30.md](PENDIENTES_PARIDAD_IOS_2026-11-30.md).
Documento de análisis: no se modificó código ni se compiló.

| Plataforma | Referencia |
|---|---|
| iOS anterior | main `8145276bb6fc72a168cc78119def2727578ec0bb` |
| iOS nueva | main `fc8563a7e97a1e68b7a88502a82e7383ccd62636` |
| Android | main `2f66aa8` más las correcciones locales sin commit (menú, menú lateral, micros según ubicación, logos de temáticas) |

Entre las dos referencias de iOS hay **41 commits sin merges**: 183 archivos,
29 535 líneas añadidas y 4077 retiradas. Se leyeron los mensajes y los cambios
de cada commit y se buscó su equivalente en el código Android.

## 1. Hallazgos que afectan a todo el trabajo

1. **El contrato de cambios de ruta ya no es compatible con Android.** El
   backend nuevo añade los motivos `traffic` y `crash`, una vigencia por motivo
   (tráfico 30 min, choque 1 h, cierre 12 h, obras y desvío 24 h), un quorum
   configurable (mínimo 2) y los campos `via`, `endLat`, `endLon`, `path`
   (polilínea codificada) y `simulated`. El snapshot incluye `quorum`, admite
   hasta 900 000 bytes y los recibos traen `confirmations`, `required` y el
   código `invalid_path`. `RouteChangesService.kt` descarta los avisos que
   vencen después de 910 s y los snapshots de más de 300 000 bytes, así que
   **con el backend nuevo Android no mostraría ningún aviso**. Se resuelve en la fase 2.
2. **Cambian reglas del planificador** (commit 67dfb16). Una opción solo es
   recomendable si se camina menos del 80 % de la distancia directa y tarda como
   máximo 1,5 × la más rápida + 300 s. Se comprueban hasta 6 opciones, la
   búsqueda se amplía a 3 km si no hay micros cerca y, si ninguna cumple la
   caminata real, se sugiere la de menos caminata con un aviso. El cálculo usa el
   recorrido vigente: los tramos cerrados se sustituyen por su calle nueva.
   Requiere casos de referencia nuevos en `route-comparison.json`.
3. **Recursos compartidos:** de los 71 fijados, 68 siguen iguales. Cambian
   `negocios_promocionados.json` (catálogo v7: 270 locales demo; los 100
   anteriores se desplazan unos 30 m hacia la vereda), `sedes-empresas-trujillo.json`
   y el catálogo de traducciones, que pasa de **1958 a 2553 entradas**.
   También cambia la tira `bus-giros.png` del micro 3D del mapa, con el mismo
   contrato de 36 fotogramas de 168 px que usa `MapMarkers.kt`.
4. **Modelos 3D:** los USDZ `colectivo`, `combi` y `micro` cambiaron de bytes,
   pero se compararon con usd-core todos sus prims, atributos, relaciones y
   metadatos y **no hay ninguna diferencia de contenido**. No hace falta
   regenerar las mallas Android.
5. **Referencia de paridad:** 22 de las 36 fuentes iOS fijadas en
   `parity/reference.json` cambiaron. La referencia pasará a `fc8563a` al cerrar
   cada fase. Además, la ruta del catálogo está escrita como
   `traducciones.json` y en iOS es `Traducciones.json`: solo funciona en un
   sistema de archivos que no distingue mayúsculas.
6. **Backend de avisos remotos:** `push_service.py` y `route_changes.py`
   cambiaron (texto «varios usuarios» y solo obras, cierres y desvíos generan
   aviso). El paquete `integrations/backend-push` de la fase 7 está fijado a
   `8145276` y hay que rehacerlo sobre `fc8563a`.
7. **Correcciones locales frente a iOS:** iOS retiró el botón «N micros»
   (b9fffe9), que Android conserva cuando hay ubicación, y volvió a cambiar el
   selector de empresa en fc8563a («Seleccionar empresa» con navegación a la
   sede). Los logos locales siguen sirviendo; la hoja cambiará en la fase 5.

## 2. Comparación por fase

Estado en Android: **Falta**, **Parcial** o **Igual** (no requiere cambios).

### Fase 1 — Referencia y continuidad

| Commit | Cambio en iOS | Android hoy | Trabajo en Android |
|---|---|---|---|
| e4eb89b | Traducciones de los textos nuevos | Parcial: catálogo de 1958 entradas | Actualizar `assets/traducciones.json` (2553), revisar el complemento Android y `verificar_idiomas.py` |
| 1fa4228 | Solo orientación vertical | Falta: la actividad gira | `screenOrientation="portrait"` en `MainActivity`. Android 16 ignora la restricción en pantallas de 600 dp o más con targetSdk 36 |
| 5a73c56 | «Seguir en segundo plano» opcional durante un viaje, con consentimiento propio; lectura fresca del GPS (menos de 20 s) para el botón de ubicación | Falta: la baliza se pausa en `onStop` | Servicio en primer plano de tipo `location` con notificación, solo con preferencia activa, contribución activa y viaje en curso. Interruptor en Ajustes y en «Estoy en un micro» |
| f772150 | Conectividad y modo offline (automático o manual); sin red, las caminatas se estiman al instante | Falta: no se vigila la red; `OfflineMapSheet` solo explica límites | `ConnectivityManager`, preferencia de modo offline, estado en Perfil y Directions que falla al instante sin red |
| 1cd59d6 | Sin red, el buscador sugiere paraderos del feed y lugares guardados | Falta | Búsqueda local en el Mapa, ligada al modo offline. Se propone hacerla en esta fase y no en la 3 |
| e0072fe | Reafirma el tema al cambiar de pantalla | Igual: en iOS solo cambia un comentario | Comprobar que ninguna pantalla Android fuerce su tema |

### Fase 2 — Rutas, desvíos y backend

| Commit | Cambio en iOS | Android hoy | Trabajo en Android |
|---|---|---|---|
| fc0cdc1 | Cambios confirmados dibujados en el mapa, presentación común por motivo, alternativas que avisan, desvío grabado durante el viaje para reportarlo | Parcial: recibe y lista avisos; no los dibuja ni tiene tráfico/choque ni trazador de desvío | Contrato nuevo, capa de avisos en el mapa, motivos y trazador |
| 5438b8c | El aviso tocado sigue destacado 2 min tras cerrar su hoja | Falta | Estado de destacado en `MapaViewModel` |
| 4f8d491 | Un toque agrupa avisos del mismo motivo a 60 m o del mismo lugar a 500 m; tope de 60 | Falta | Agrupación y hoja por lugar |
| fd8bfce | Hoja de cambios con fichas de líneas y leyenda de trazos | Parcial: `RouteChangesSheet.kt` anterior | Rediseño de la hoja |
| 67dfb16 | Recorrido vigente con desvíos, reglas nuevas de recomendación y «RECORRIDO CON CAMBIOS» en Rutas | Falta | `TransitPlanner`, recorrido vigente, Rutas y navegación; casos de referencia nuevos |
| b198501, 8edac6e, d0e6dc4, 008214c, 0e682c3, 5ec995c, 0fe613d, 3612454, cbddc0b, 4ceec1a | Backend y presentación: quorum configurable, incidencias simuladas, micros por desvíos, ocupación según la hora de Lima, hasta 25 micros simulados, sesiones de 15 min, obras reales y desvío de Piérola | Sin código Android equivalente | Aceptar el contrato nuevo y avisos simulados; probar micros fuera del shape sobre desvíos; rehacer el paquete FCM |

### Fase 3 — Mapa, búsqueda y navegación

| Commit | Cambio en iOS | Android hoy | Trabajo en Android |
|---|---|---|---|
| b9fffe9 | Sin botón «N micros», hasta 25 micros, tarjetas más compactas (228 pt), fila de 84 pt escalable, «DATOS RECIENTES» en gris | Parcial: opciones Todos/5/10/15/20, tarjeta de 256 dp, panel de 112 dp | Opción 25, retirar el botón, compactar tarjetas y panel |
| b9ae51b | Tarjeta de ruta compacta (‹ 1/2 ›, acciones en una fila) y nuevo encuadre | Parcial: `ResumenItinerario` anterior | Rediseño y margen de cámara 0,95/0,35 |
| 3739cf8, c807f7c | Ficha del micro rehecha; oculta controles y tarjetas mientras está abierta | Parcial: `BusDetailPopup` anterior | Rediseño y animación solo de deslizamiento |
| 2fc25f3 | Nueva tira del micro 3D | Parcial: tira anterior | Sustituir `drawable-nodpi/bus_giros.png` |
| 334d7d9 | Hoja de búsqueda con sugeridos, guardados e historial persistente | Parcial: buscador en el panel y `DestinosGuardadosSheet` | Hoja nueva e historial con clave propia |
| 7b5acfe | Navegación: elegir paradero de bajada, aviso si se pasó, cambios de ruta, pantalla encendida, confirmación al cerrar | Falta | `NavegacionScreen` y su modelo |
| fc8563a (Mapa) | Hoja de leyenda del mapa; ajustes en búsqueda y menú lateral | Falta | `MapaLeyendaSheet` equivalente |
| 4279d2a | Locales con cupón a 180 m o menos de la ruta, hasta 12 burbujas | Parcial: burbujas solo en el demo de seguimiento | Depende de `PromocionesEnRuta` (fase 4): se propone moverlo a esa fase |

### Fase 4 — Negocios, cupones y monedero

| Commit | Cambio en iOS | Android hoy | Trabajo en Android |
|---|---|---|---|
| edc2414 | Promociones en la ruta del seguimiento, sin buscador, cupones tipo ticket | Parcial: demo con buscador y fichas de negocio | Motor de promociones, retirar el buscador, cupón ticket |
| b0c6dff | Catálogo v7 (270 locales), fichas nuevas, cupón con Code 128 y locales de comida de Apple Maps a 120 m o menos | Parcial: catálogo de 100 y `CodigoBarras.kt` (Code 128) | Catálogo y fichas. Los locales reales necesitan Google Places (decisión pendiente) |
| 86364f9, 345065e | Cupones raspables con confeti, burbujas más grandes que se balancean | Falta | Raspado y animaciones respetando reducir movimiento y TalkBack |
| 1c6c024 | Recarga con Yapo (afiliación) y Plun (solicitud de 3 min), constancias, QR por lector o desde Fotos; se retira el QR propio para cobrar | Parcial: recarga y pago simples; `QRPasajeSheet` de cobro | Flujos simulados, constancias, lectura desde galería y retirar el QR de cobro. El movimiento añade un `origen` opcional |

### Fase 5 — Perfil, Seguridad y accesibilidad

| Commit | Cambio en iOS | Android hoy | Trabajo en Android |
|---|---|---|---|
| 206cc2d | Reportar publicación, visor de fotos de Comunidad, zonas por categoría, punto de subida a 200 m o menos | Parcial: zonas fijas sin categorías; sin reporte ni visor | Hojas nuevas y validación del punto |
| 2623a83 | Respaldos manuales: crear, importar, restaurar (solo claves conocidas y con copia previa), compartir y eliminar | Parcial: copia antes de restablecer y exportación | Completar respaldos sin admitir credenciales |
| f3e15a8 | Números de la agenda con marcas invisibles, otros dígitos o extensión | Parcial: selector sin normalización | Normalizar y pedir nombre si falta |
| 58fab1b | Cada sección de Seguridad con su desplazamiento | Probablemente igual | Comprobar en dispositivo |
| 18cbd39 | Sección «En RutaUTP» en la ayuda de VoiceOver | Parcial: ayuda de accesibilidad | Equivalente para TalkBack |
| fc8563a (Perfil) | Identidad de muestra, empresa y sede en datos personales, selector «Seleccionar empresa», sede primero en Guardado sin reescribir favoritos, mapa completo de un lugar, recordatorios con la sede | Parcial | Datos personales, selector, `LugaresStore` y recordatorios con migración compatible |

### Fase 6 — Modelos 3D y validación final

| Commit | Cambio en iOS | Android hoy | Trabajo en Android |
|---|---|---|---|
| 1106f27 | Precarga de modelos, una lectura por sesión y visor reutilizado | Parcial: carga diferida | Precarga de mallas y reutilización del visor |
| fc8563a (3D) | USDZ con otros bytes | Igual: mismo contenido | Ninguno |

## 3. Decisiones y límites

- **Locales reales junto a la ruta:** el equivalente de Apple Maps es Google
  Places (búsqueda cercana con la clave web). Tiene costo por consulta.
- **Segundo plano:** Android exige un servicio en primer plano con notificación
  visible, permisos `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_LOCATION`, y
  arrancarlo con la app visible. Se iniciaría al comenzar el viaje, no al salir.
- **Compilación:** desde este entorno no se puede compilar ni ejecutar pruebas
  (sin acceso a los repositorios Maven). Cada fase se valida en la computadora
  del equipo con el comando habitual de `gradlew.bat`.
- **Referencia fija:** iOS `fc8563a` durante toda la actualización. Commits
  posteriores se registrarán sin incorporarlos a mitad de una fase.
