# Lugares de Trujillo

El catálogo incluido en `assets/lugares-trujillo.tsv` contiene datos de
[© OpenStreetMap contributors](https://www.openstreetmap.org/copyright).
La base derivada se distribuye bajo la
[Open Database License 1.0](https://opendatacommons.org/licenses/odbl/1-0/).
El archivo completo se incluye en el APK y en `app/src/main/assets`.

La fuente es el [extracto de Perú de Geofabrik](https://download.geofabrik.de/south-america/peru.html)
del 17 de diciembre de 2026. El generador conserva lugares con nombre, sus
variantes y una ubicación de referencia. Para los edificios utiliza el centro
del rectángulo que los contiene. La entrada peatonal puede estar en otra calle.
La séptima columna opcional identifica establecimientos de comida, cafeterías,
panaderías y mercados mediante las etiquetas de actividad del mapa. Estos
locales no tienen cupones asociados.
El buscador reconoce Mall Plaza Trujillo también por su nombre anterior.

Para actualizarlo se usa el mismo entorno descrito en
[Red peatonal](../docs/RED_PEATONAL.md). Desde la raíz del repositorio, ejecutar
`python3 tools/generar_lugares_trujillo.py /ruta/al/peru-261217.osm.pbf`.
