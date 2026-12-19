"""Índice de lugares de Trujillo. © OpenStreetMap contributors, ODbL 1.0."""
from pathlib import Path
import sys
import unicodedata

import osmium

TIPOS = ("amenity", "shop", "tourism", "leisure", "office", "historic", "place", "public_transport")
DESTACADOS = {"mall", "university", "hospital", "stadium", "museum", "city", "town", "bus_station",
              "marketplace", "square", "airport", "supermarket", "cinema", "park"}


def normalizar(s):
    return " ".join("".join(" " if not c.isalnum() else c for c in
                            unicodedata.normalize("NFD", s.lower()) if not unicodedata.combining(c)).split())


def dentro(p):
    return p.valid() and -8.26 <= p.lat <= -7.96 and -79.16 <= p.lon <= -78.91


def tipo_comida(t):
    # Solo locales públicos con una actividad alimentaria indicada en el mapa.
    if t.get("amenity") in {"restaurant", "fast_food", "cafe", "ice_cream", "food_court", "marketplace"}:
        return t["amenity"]
    if t.get("shop") in {"bakery", "pastry", "coffee", "ice_cream", "supermarket", "deli"}:
        return t["shop"]
    return ""


def lugares(archivo):
    elementos = (osmium.FileProcessor(archivo).with_locations("sparse_mem_array")
                 .with_filter(osmium.filter.KeyFilter("name"))
                 .with_filter(osmium.filter.KeyFilter(*TIPOS)))
    for obj in elementos:
        if obj.is_node():
            if not dentro(obj.location):
                continue
            lat, lon = obj.location.lat, obj.location.lon
        elif obj.is_way() and obj.is_closed() and obj.nodes and dentro(obj.nodes[0].location):
            puntos = [n.location for n in obj.nodes if dentro(n.location)]
            lat = (min(p.lat for p in puntos) + max(p.lat for p in puntos)) / 2
            lon = (min(p.lon for p in puntos) + max(p.lon for p in puntos)) / 2
        else:
            continue
        t = obj.tags
        if t.get("access") in ("no", "private") or t.get("shop") in ("vacant", "no"):
            continue
        nombre = " ".join(t["name"].split())
        if len(nombre) < 2 or nombre.isdigit():
            continue
        calle = " ".join(filter(None, (t.get("addr:street"), t.get("addr:housenumber"))))
        detalle = ", ".join(filter(None, (calle, t.get("addr:suburb") or t.get("addr:city"))))
        alias = [t.get(k, "") for k in ("short_name", "alt_name", "old_name", "brand")]
        if obj.is_way() and obj.id == 103019624:
            alias.extend(["mall plaza trujillo", "mall aventura plaza trujillo", "mallplaza trujillo"])
        nivel = int(any(t.get(k) in DESTACADOS for k in TIPOS))
        clave = normalizar(" ".join([nombre, *alias]))
        if clave:
            fila = nombre, " ".join(detalle.split()), round(lat, 6), round(lon, 6), nivel, clave
            tipo = tipo_comida(t)
            yield (*fila, tipo) if tipo else fila


if __name__ == "__main__":
    archivo = Path(__file__).resolve().parents[1] / "app/src/main/assets/lugares-trujillo.tsv"
    filas = sorted(set(lugares(sys.argv[1])))
    with archivo.open("w", encoding="utf-8") as f:
        for fila in filas:
            f.write("\t".join(map(str, fila)) + "\n")
    print(len(filas), "lugares,", archivo.stat().st_size, "bytes")
