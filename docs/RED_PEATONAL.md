# Caminatas de la guía de destinos

La base derivada `app/src/main/assets/trujillo-peatonal.bin` contiene datos de
[© OpenStreetMap contributors](https://www.openstreetmap.org/copyright).
Se distribuye bajo la [Open Database License 1.0](https://opendatacommons.org/licenses/odbl/1-0/).
El extracto de [Perú de Geofabrik](https://download.geofabrik.de/south-america/peru.html)
usado fue `peru-261217.osm.pbf` (MD5 `a364580e8098b9f8647f822ddd5407e1`).
El binario está incluido en el APK en `assets/trujillo-peatonal.bin`.

Para regenerar los datos desde la raíz del repositorio, usa un entorno virtual
de Python e indica la ruta al extracto descargado. Un extracto posterior recoge
las ediciones recientes del mapa.

```sh
python3 -m pip install osmium==4.4.0
python3 tools/generar_red_peatonal.py /ruta/al/peru-261217.osm.pbf
```

El generador recorta Trujillo y alrededores, filtra vías y barreras según las
etiquetas de acceso, excluye vías peatonales de sentido único y conserva el
componente conexo más grande. Los cruces comparten el identificador del nodo.
Se subdividen arcos extensos en latitud para acotar la búsqueda por segmento.
El formato RTP1 guarda enteros de 32 bits en orden big endian. Tras la firma
vienen el número de nodos, el número de arcos y el salto máximo de latitud.
Siguen las latitudes y longitudes en dos vectores E7, los desplazamientos de
adyacencia (uno por nodo más el final) y los índices de vecinos.

La guía ajusta cada extremo al segmento más cercano hasta 85 m y busca el
camino por distancia con A*. Solo dibuja el recorrido sobre la red. Las
distancias incluyen una estimación de acceso entre cada marcador y su calle.
Las entradas a predios, veredas, barreras y cruces dependen de la cobertura
cartográfica. Si falta un tramo, la guía conserva la consulta de Directions
cuando está configurada y hay conexión. Si tampoco devuelve un recorrido,
la tarjeta indica la estimación y el mapa omite ese tramo.
