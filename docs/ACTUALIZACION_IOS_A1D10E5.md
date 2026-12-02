# Actualización a iOS a1d10e5

Continúa `ACTUALIZACION_IOS_FC8563A.md`. Adapta los 12 commits que iOS publicó después de `fc8563a`, entre el 30 de noviembre y el 1 de diciembre de 2026.

## Fase 0 — Referencia

- `d0f0efe`: la referencia fijada pasa a `a1d10e5`. Se copió el catálogo compartido de traducciones y se registraron las huellas de los archivos iOS revisados que cambiaron. La integración continua, los contratos de entrega y push y el paquete del backend apuntan a la nueva referencia. Los archivos del backend que usa Android no cambian.

## Fase 7 — Mapa y viaje

- `300efc8`: con el destino a 1 km o menos en línea recta, la tarjeta de ruta muestra «Ve caminando» (`CaminataDirecta`, `CaminataDirectaResumen`).
  - El camino a pie sale de Directions; sin indicaciones se estima en línea recta (×1,25) y la tarjeta lo dice.
  - Si las calles dan un rodeo de más de 1,6 km, se comparan los micros. Si ninguno deja más cerca, se sigue a pie con su explicación.
  - Ir a pie funciona aunque las rutas UTP estén pendientes.
  - La tarjeta se tambalea, salvo con «Quitar animaciones», con TalkBack o con la app en segundo plano.
  - Ayuda cercana marca «Puedes ir caminando» solo desde la ubicación real.
- `00603f1`: al elegir la línea en «Estoy en un micro», la ubicación actual queda como punto de subida, con la calle escrita sin reemplazar lo que haya escrito la persona.
  - Solo cuenta una lectura de los últimos 30 s, con 100 m de precisión o mejor y a 200 m o menos de la línea (`UbicacionPuntual`). Con la ubicación aproximada de Android no se marca nada.
  - Al comenzar sin punto se espera hasta 4 s a una lectura; el viaje empieza igual sin ella.
  - Quitar el punto evita que vuelva a ponerse.
- `beacb63`: durante el viaje, el 105 y los contactos de emergencia aparecen sobre «Mi ubicación» (`BotonesEmergenciaViaje`). Abren la app Teléfono con el número, igual que la confirmación de iOS.
  - Hasta 3 contactos (`ContactosEmergenciaStore`). El primero sigue en `PreferenciasPerfilStore` con sus claves de siempre; los demás usan `_2` y `_3`, y quitar uno sube los siguientes.
  - Datos personales los lista y permite añadir otro. Seguridad ofrece llamar a los contactos 2 y 3.
  - El respaldo incluye las claves nuevas.
- `48f27d7`: el mapa sin ruta ni viaje muestra hasta 100 avisos, y cada tramo o calle nueva se dibuja una sola vez aunque lo compartan varias líneas.
- `8d3985e`: «Micros en el mapa» añade «Todos» y empieza en 10 en una instalación nueva. Un valor guardado se conserva; uno ilegible muestra todos sin reescribirse.
- `a1d10e5`: la ventana del Modo Señas mide lo mismo que la tarjeta. Solo la tarjeta recibe toques, incluida la X, y el resto pasa a la app.

Validación: compilación y pruebas en la integración continua al subir la fase; la prueba en un teléfono queda pendiente.

## Fase 8 — Reporte guiado y ubicación en vivo

- `a6e75ab`: Reportar empieza por «¿Qué pasó?» y basta con elegirlo para enviar (`ReporteSeguridad`, `ReportarIncidenteSheet`).
  - En un robo se marca qué se llevaron. También se registran el lugar (con línea o placa en el micro), cuándo y la ubicación por GPS o en el mapa; hay llamada al 105 y opción anónima. La hoja abre a alto completo.
  - La confirmación resume el reporte, permite compartirlo y sugiere pasos con llamadas al 105, al 106, a la Línea 100 o al contacto. Mantiene el aviso de que no se envía a un servidor.
  - Desaparece «Tipo de reporte»: Sugerencia y Otro pasan a «Sugerencia o comentario», con su propio formulario.
  - La descripción se puede dictar con el reconocimiento de voz de Android, también en Publicar en la comunidad (`DictadoVoz`, permiso de micrófono). Un toque fuera del campo cierra el teclado.
  - Adaptaciones: el paso del celular remite a Encontrar mi dispositivo de Google, y el enlace del reporte usa Google Maps.
- `e9de001`: durante el viaje, un botón sobre las llamadas comparte la ubicación (`UbicacionEnVivo`, `CompartirUbicacion`).
  - En vivo, por 15 minutos o 1 hora, con un enlace que termina con el viaje, al vencer o al dejar de compartir. Se revoca en el servicio y se puede compartir o copiar.
  - También se puede enviar un punto fijo de Google Maps. El servicio se configura con `RUTA_UBICACION_URL` en `local.properties`; sin él solo se envía el punto fijo.
  - Diferencias: la hoja para compartir de Android no informa si se envió, así que cancelar el primer envío no cierra la sesión, y no lleva la tarjeta de vista previa de iOS. Con la app en segundo plano las lecturas siguen solo si está activa la ayuda en segundo plano del viaje.

## Fase 9 — TalkBack y presentación

- `fe6f5c5`: en el mapa, TalkBack lee primero «Abrir menú» y los controles, y después el mapa (`mapaDespuesDeControles`).
  - El menú lateral abre como diálogo de Android, con título de panel: los controles del mapa quedan fuera del recorrido mientras está abierto.
  - Al cerrarlo, el foco vuelve al botón del menú, en el mapa y durante un viaje (`FocoAccesible`, espera de 350 ms).
- `54543bf`: Navegación, Explorar recorrido, Demo de seguimiento, Paraderos iluminados, el selector de ubicación, el punto de subida y el detalle de un lugar guardado leen el mapa después de cabeceras y controles.
  - El foco va al título de la alerta de llegada, del resumen de la demo, del resultado del escáner QR, de la constancia de recarga, de la billetera y de la ficha del micro (`recordarFocoDeTitulo`).
  - La alerta de llegada y el resumen de la demo son diálogos.
  - «Atrás» cierra la ficha del micro y el escáner del carné; mientras se confirma un pago, no se puede cerrar.
- `8db5ec1` y `5a8a308`: son cambios del backend y de la guía de la presentación (la subida por Piérola, las incidencias simuladas y las sesiones de 30 minutos). Android recibe esos datos por el canal de cambios de ruta. Los 10 micros por defecto quedaron en la fase 7.

## Cierre

Los 12 commits de iOS posteriores a `fc8563a`, hasta `a1d10e5`, quedan adaptados en las fases 7 a 9. Falta comprobarlos en un teléfono, igual que el balanceo de las burbujas de negocios (fase 4).

## Fase 10 — Paradero del viaje como punto de subida (iOS d2a5fed)

- Con un viaje planificado, si la ubicación actual está a más de 200 m de la línea, es imprecisa o falta el permiso, «¿Dónde subiste?» marca el paradero donde la guía sube a ese micro, también el del transbordo. Muestra «Paradero de tu viaje» y escribe el nombre del paradero como referencia, salvo que el feed no le dé nombre (`GTFSNombreParser.nombreRegistrado`).
- Con viaje planificado ya no se espera al GPS (hasta 8 s al elegir la línea, 4 s al comenzar): sin una lectura reciente, el paradero sirve de inmediato.
- Sin viaje planificado y lejos de la línea, la nota dice a qué distancia está la persona en lugar de prometer que se usará su ubicación (`distanciaLegible`).
- La referencia fijada pasa a `d2a5fed` con su catálogo de traducciones; el backend no cambia. El cambio del README de iOS (esquemas de Xcode) no aplica a Android.
