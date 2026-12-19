"""Genera el grafo de Trujillo. Datos © OpenStreetMap contributors, ODbL 1.0."""
import math
import struct
import sys
from collections import defaultdict
from pathlib import Path

import osmium


def dentro(p):
    return p.valid() and -8.26 <= p.lat <= -7.96 and -79.16 <= p.lon <= -78.91


CALLES = set("residential living_street footway pedestrian path steps unclassified road "
             "service primary primary_link secondary secondary_link tertiary tertiary_link".split())
PERMISO = {"yes", "designated", "permissive", "official"}


def caminable(tags):
    pie = tags.get("foot")
    if pie and pie not in PERMISO:
        return False
    if tags.get("area") == "yes" or tags.get("oneway:foot") in ("yes", "1", "-1"):
        return False
    if not pie and (tags.get("access") not in (None, *PERMISO)
                    or tags.get("sidewalk") == "separate"
                    or tags.get("service") in ("driveway", "parking_aisle", "drive-through")):
        return False
    tipo = tags.get("highway")
    return tipo in CALLES or (pie in PERMISO and tipo in ("track", "cycleway", "trunk", "trunk_link"))


def extraer(archivo):
    puntos = {}
    vecinos = defaultdict(set)
    bloqueados = set()
    # Los nodos sin etiquetas solo hacen falta en el índice de ubicaciones.
    elementos = (osmium.FileProcessor(archivo).with_locations("sparse_mem_array")
                 .with_filter(osmium.filter.KeyFilter("barrier", "highway")))
    for obj in elementos:
        if obj.is_node():
            if dentro(obj.location) and "barrier" in obj.tags:
                acceso = obj.tags.get("foot", obj.tags.get("access"))
                if acceso not in PERMISO and (acceso is not None or obj.tags["barrier"] in
                                               ("wall", "fence", "block", "retaining_wall")):
                    bloqueados.add(obj.id)
            continue
        if not obj.is_way() or not obj.nodes or not dentro(obj.nodes[0].location) or not caminable(obj.tags):
            continue
        previo = None
        for n in obj.nodes:
            if n.ref in bloqueados or not dentro(n.location):
                previo = None
                continue
            puntos[n.ref] = (n.location.y, n.location.x)
            if previo is not None and previo != n.ref:
                vecinos[previo].add(n.ref)
                vecinos[n.ref].add(previo)
            previo = n.ref
    return puntos, vecinos


def componente_principal(vecinos):
    # Evita que el ajuste al segmento más próximo elija un pasillo aislado.
    pendientes = set(vecinos)
    mayor = set()
    while pendientes:
        cola = [pendientes.pop()]
        for nodo in cola:
            for otro in vecinos[nodo]:
                if otro in pendientes:
                    pendientes.remove(otro)
                    cola.append(otro)
        if len(cola) > len(mayor):
            mayor = set(cola)
    return mayor


def escribir(puntos, vecinos, destino):
    nodos = componente_principal(vecinos)
    # Acotar solo la extensión en latitud permite localizar segmentos por
    # búsqueda binaria sin construir una cuadrícula en el teléfono.
    salto = 5000  # 0,0005 grados en unidades E7
    nuevo = 0
    for a in sorted(nodos):
        for b in sorted(vecinos[a]):
            if b <= a:
                continue
            y, x = puntos[a]
            dy, dx = puntos[b][0] - y, puntos[b][1] - x
            tramos = math.ceil(abs(dy) / salto)
            if tramos <= 1:
                continue
            vecinos[a].remove(b)
            vecinos[b].remove(a)
            anterior = a
            for i in range(1, tramos):
                nuevo -= 1
                nodos.add(nuevo)
                puntos[nuevo] = (y + round(dy * i / tramos), x + round(dx * i / tramos))
                vecinos[anterior].add(nuevo)
                vecinos[nuevo].add(anterior)
                anterior = nuevo
            vecinos[anterior].add(b)
            vecinos[b].add(anterior)
    ids = sorted(nodos, key=lambda n: (puntos[n], n))
    indice = {n: i for i, n in enumerate(ids)}
    offsets = [0]
    arcos = []
    for n in ids:
        arcos.extend(sorted(indice[v] for v in vecinos[n]))
        offsets.append(len(arcos))
    with destino.open("wb") as f:
        f.write(struct.pack(">4siii", b"RTP1", len(ids), len(arcos), salto))
        for campo in (0, 1):
            f.write(struct.pack(f">{len(ids)}i", *(puntos[n][campo] for n in ids)))
        for datos in (offsets, arcos):
            f.write(struct.pack(f">{len(datos)}i", *datos))
    print(len(ids), "nodos,", len(arcos) // 2, "segmentos,", destino.stat().st_size, "bytes")


if __name__ == "__main__":
    salida = Path(__file__).resolve().parents[1] / "app/src/main/assets/trujillo-peatonal.bin"
    escribir(*extraer(sys.argv[1]), salida)
