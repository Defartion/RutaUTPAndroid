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
