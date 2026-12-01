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
- Pendientes: capa y agrupación de avisos, recorrido vigente, preferencias del planificador, escenarios y adaptación del backend de avisos remotos.

## Fases siguientes

3. Mapa y navegación.
4. Negocios, cupones y monedero de demostración.
5. Comunidad, perfil, seguridad y accesibilidad.
6. Precarga 3D y cierre de actualización.
