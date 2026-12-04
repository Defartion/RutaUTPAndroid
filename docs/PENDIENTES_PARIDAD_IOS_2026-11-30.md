# RutaUTP — actualización de Android respecto a iPhone

Fecha de revisión: **30 de noviembre de 2026** (hora de Perú).

## Repositorios y referencias

| Plataforma | Repositorio | Rama | Último commit publicado y consultado |
|---|---|---|---|
| iPhone (iOS) | [JDiazD33/RutaUTP](https://github.com/JDiazD33/RutaUTP) | main | [fc8563a](https://github.com/JDiazD33/RutaUTP/commit/fc8563a7e97a1e68b7a88502a82e7383ccd62636) |
| Android | [Defartion/RutaUTPAndroid](https://github.com/Defartion/RutaUTPAndroid) | main | [2f66aa8](https://github.com/Defartion/RutaUTPAndroid/commit/2f66aa8136cd9a1f62548292a710335d6738f1a4) |

La referencia de iOS utilizada en las ocho fases anteriores fue [8145276](https://github.com/JDiazD33/RutaUTP/commit/8145276bb6fc72a168cc78119def2727578ec0bb). Desde ese punto, iPhone incorporó **41 commits nuevos**.

El 14 y el 17 de noviembre corregimos localmente en Android el botón del menú, el espacio inferior del menú lateral, la aparición de micros según la ubicación y las tarjetas de temáticas de colores. Esas correcciones siguen en el checkout local y todavía no forman parte del último commit publicado de Android. Deben conservarse al comenzar la actualización.

Los 41 commits corresponden al nuevo trabajo de iOS desde la referencia anterior. Son el universo de cambios que falta contrastar con Android. Algunas funcionalidades ya existen total o parcialmente en Android, de modo que la revisión de cada diferencia debe determinar qué se puede reutilizar y qué hay que implementar.

[Comparación completa de los 41 commits de iOS en GitHub](https://github.com/JDiazD33/RutaUTP/compare/8145276bb6fc72a168cc78119def2727578ec0bb...fc8563a7e97a1e68b7a88502a82e7383ccd62636).

## Resumen del trabajo propuesto

El objetivo es mantener la mayor fidelidad funcional y visual posible con iPhone, respetando los permisos, componentes, navegación y servicios propios de Android. Trabajar exclusivamente a partir de las ramas **main** y mantener una referencia fija durante cada fase.

| Fase de actualización | Trabajo que se debe revisar y adaptar | Prioridad |
|---|---|---|
| 1. Referencia y continuidad | Comparar los 41 commits con el código actual, incluyendo las correcciones locales. Revisar orientación vertical, conectividad, modo offline, seguimiento opcional en segundo plano y conservación del tema. | Alta |
| 2. Rutas, desvíos y backend | Revisar obras, cierres, incidencias, rutas alternativas, quórum de reportes, protocolos compartidos, simulación y ocupación. Verificar con datos de prueba que el mapa y el cálculo de viajes sean coherentes. | Alta |
| 3. Mapa, búsqueda y navegación | Adaptar la nueva organización del mapa, límite de 25 micros, ficha del micro, leyenda, nuevos avisos, búsqueda con recientes y guardados, navegación al paradero de bajada y tarjeta de ruta. Revisar la aparición de negocios y promociones durante el viaje. | Alta |
| 4. Negocios, cupones y monedero | Revisar las fichas de negocios, negocios cercanos al recorrido, presentación de cupones, animaciones, recarga demostrativa con Yapo y Plun, y pago QR de demostración. Mantener los contratos de saldo y persistencia existentes. | Media |
| 5. Perfil, Seguridad y accesibilidad | Revisar fotos, reportes, zonas, contactos de emergencia de la agenda, empresa y sede de trabajo en datos personales, respaldos manuales, traducciones, TalkBack y posición de desplazamiento por sección. | Alta |
| 6. Modelos 3D y validación final | Comparar el nuevo micro 3D del mapa y la carga de modelos de Rutas. Verificar tiempos de respuesta, temas claro y oscuro, texto grande, permisos, continuidad del viaje y comportamiento en teléfonos reales. Revisar la documentación de presentación. | Alta |

### Criterios para la implementación

- Comparar los cambios de iPhone con las funcionalidades que ya tiene Android antes de implementar cada fase.
- Utilizar equivalencias nativas: SwiftUI → Jetpack Compose, MapKit → servicios de mapas de Android, VoiceOver → TalkBack, y mecanismos de seguimiento en segundo plano conformes a Android.
- Mantener las preferencias, lugares, líneas, viajes y datos locales existentes.
- Conservar la opción de **Conexión de transporte** en Perfil mientras se decide su ubicación definitiva. La diferencia respecto a iPhone responde a la configuración de cuentas de transporte por dispositivo y de la búsqueda de Google.
- Validar cada fase mediante compilación, pruebas y revisión visual. La última corrección local aprobó 285 pruebas unitarias y 39 capturas de referencia. La comprobación de GPS y de interacción en un teléfono real continúa pendiente.
- La integración de notificaciones FCM de la fase 7 sigue preparada. Su activación y validación de extremo a extremo dependen de disponer del proyecto Firebase y del servidor de pruebas.

## Commits de iPhone pendientes de comparación

Ordenados del más reciente al más antiguo por fecha de Perú. Los identificadores enlazan directamente a cada commit.

### 30 de noviembre — 2 commits

| Commit | Cambio |
|---|---|
| [fc8563a](https://github.com/JDiazD33/RutaUTP/commit/fc8563a) | Mapa y Perfil: leyenda del mapa, empresa y sede en datos personales. |
| [4ceec1a](https://github.com/JDiazD33/RutaUTP/commit/4ceec1a) | Presentación: reportes en vivo sobre obras reales y desvío oficial de Piérola. |

### 29 de noviembre — 3 commits

| Commit | Cambio |
|---|---|
| [345065e](https://github.com/JDiazD33/RutaUTP/commit/345065e) | Burbujas de negocios más grandes, animación de cupones y más confeti durante el raspado. |
| [1c6c024](https://github.com/JDiazD33/RutaUTP/commit/1c6c024) | Monedero: recarga con Yapo y Plun y pago con QR mediante lector. |
| [86364f9](https://github.com/JDiazD33/RutaUTP/commit/86364f9) | Mejora de fichas de negocios y cupones raspables en ruta. |

### 28 de noviembre — 2 commits

| Commit | Cambio |
|---|---|
| [b0c6dff](https://github.com/JDiazD33/RutaUTP/commit/b0c6dff) | Negocios de Apple Maps y con cupones a lo largo de toda la ruta, con nuevas fichas. |
| [67dfb16](https://github.com/JDiazD33/RutaUTP/commit/67dfb16) | Las rutas respetan obras, cierres y desvíos y siempre sugieren una opción. |

### 26 de noviembre — 8 commits

| Commit | Cambio |
|---|---|
| [4279d2a](https://github.com/JDiazD33/RutaUTP/commit/4279d2a) | Negocios con cupón junto a la ruta del viaje. |
| [edc2414](https://github.com/JDiazD33/RutaUTP/commit/edc2414) | Seguimiento con promociones en ruta, sin buscador y con cupones tipo ticket. |
| [58fab1b](https://github.com/JDiazD33/RutaUTP/commit/58fab1b) | Cada sección de Seguridad conserva su posición de desplazamiento. |
| [1106f27](https://github.com/JDiazD33/RutaUTP/commit/1106f27) | Los modelos 3D de Rutas aparecen sin esperar. |
| [f3e15a8](https://github.com/JDiazD33/RutaUTP/commit/f3e15a8) | El contacto de emergencia admite números de la agenda. |
| [334d7d9](https://github.com/JDiazD33/RutaUTP/commit/334d7d9) | Nueva hoja de búsqueda de destinos con recientes y guardados. |
| [fd8bfce](https://github.com/JDiazD33/RutaUTP/commit/fd8bfce) | Hoja de cambios de ruta confirmados más clara. |
| [cbddc0b](https://github.com/JDiazD33/RutaUTP/commit/cbddc0b) | Sesiones de simulación de micros de hasta 15 minutos para presentación. |

### 17 de noviembre — 26 commits

Estos commits pertenecen a iOS y son independientes de las correcciones que hicimos ese mismo día en Android.

| Commit | Cambio |
|---|---|
| [3612454](https://github.com/JDiazD33/RutaUTP/commit/3612454) | Desvíos en todas las líneas del tramo y reportes en vivo. |
| [0fe613d](https://github.com/JDiazD33/RutaUTP/commit/0fe613d) | Los cierres y obras con calle nueva modifican el recorrido de micros simulados. |
| [5ec995c](https://github.com/JDiazD33/RutaUTP/commit/5ec995c) | Incidencias simuladas durante la presentación. |
| [4f8d491](https://github.com/JDiazD33/RutaUTP/commit/4f8d491) | Al tocar un aviso se muestra el cambio en todas las líneas afectadas. |
| [5438b8c](https://github.com/JDiazD33/RutaUTP/commit/5438b8c) | Los avisos de cambio permanecen en el mapa después de cerrar su hoja. |
| [c807f7c](https://github.com/JDiazD33/RutaUTP/commit/c807f7c) | La ficha del micro se muestra completa, incluyendo el texto. |
| [0e682c3](https://github.com/JDiazD33/RutaUTP/commit/0e682c3) | Actualización de las guías del backend y de la presentación. |
| [008214c](https://github.com/JDiazD33/RutaUTP/commit/008214c) | Simulación de hasta 25 micros y límite diario de 30 000 mensajes. |
| [d0e6dc4](https://github.com/JDiazD33/RutaUTP/commit/d0e6dc4) | Ocupación simulada según la hora de Lima. |
| [8edac6e](https://github.com/JDiazD33/RutaUTP/commit/8edac6e) | Los micros simulados recorren los desvíos vigentes. |
| [b198501](https://github.com/JDiazD33/RutaUTP/commit/b198501) | Backend con quórum configurable e incidencias simuladas. |
| [e0072fe](https://github.com/JDiazD33/RutaUTP/commit/e0072fe) | Conservación del tema elegido al cambiar de pantalla. |
| [18cbd39](https://github.com/JDiazD33/RutaUTP/commit/18cbd39) | Explicación de las funcionalidades recientes mediante VoiceOver. |
| [2fc25f3](https://github.com/JDiazD33/RutaUTP/commit/2fc25f3) | Rediseño del micro 3D del mapa. |
| [3739cf8](https://github.com/JDiazD33/RutaUTP/commit/3739cf8) | Rediseño de la ficha del micro. |
| [b9ae51b](https://github.com/JDiazD33/RutaUTP/commit/b9ae51b) | Tarjeta de ruta compacta y nuevo encuadre del recorrido. |
| [b9fffe9](https://github.com/JDiazD33/RutaUTP/commit/b9fffe9) | Mapa más despejado con visualización de hasta 25 micros. |
| [7b5acfe](https://github.com/JDiazD33/RutaUTP/commit/7b5acfe) | Mejora de navegación, paradero de bajada y avisos. |
| [2623a83](https://github.com/JDiazD33/RutaUTP/commit/2623a83) | Respaldos manuales de datos del usuario. |
| [206cc2d](https://github.com/JDiazD33/RutaUTP/commit/206cc2d) | Mejoras en Comunidad y Seguridad: fotos, reportes y zonas. |
| [fc0cdc1](https://github.com/JDiazD33/RutaUTP/commit/fc0cdc1) | Cambios de ruta confirmados visibles en el mapa. |
| [1cd59d6](https://github.com/JDiazD33/RutaUTP/commit/1cd59d6) | Búsqueda offline de destinos entre paraderos y lugares guardados. |
| [f772150](https://github.com/JDiazD33/RutaUTP/commit/f772150) | Estado de conectividad y modo offline. |
| [5a73c56](https://github.com/JDiazD33/RutaUTP/commit/5a73c56) | Seguimiento opcional en segundo plano durante un viaje. |
| [1fa4228](https://github.com/JDiazD33/RutaUTP/commit/1fa4228) | Limitación de la aplicación a orientación vertical. |
| [e4eb89b](https://github.com/JDiazD33/RutaUTP/commit/e4eb89b) | Actualización del catálogo de traducciones de los textos nuevos. |

**Total: 41 commits de iOS pendientes de comparación.**

Plan anterior: [PLAN_PARIDAD_IOS_ANDROID.md](PLAN_PARIDAD_IOS_ANDROID.md).
