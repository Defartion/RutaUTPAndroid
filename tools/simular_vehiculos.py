# simular_vehiculos.py — publicador de vehiculos sinteticos para la Fase 6.
#
# Publica posiciones de "buses reales" en rutautp/vehiculos/{id}/posicion
# sobre los shapes REALES del feed GTFS de la app (assets/gtfs/), contra el
# mismo broker configurado en local.properties (broker.emqx.io de prueba).
# Sirve para ver la flota EN VIVO en el telefono sin necesitar mas pasajeros:
# la app las consume con MQTTTrackingProvider y las muestra con badge EN VIVO
# y ETA estimado (~N MIN / SIN ETA).
#
# Uso:
#   python simular_vehiculos.py                 # 6 vehiculos, 300 segundos
#   python simular_vehiculos.py --duracion 600   # 10 minutos
#   python simular_vehiculos.py --vehiculos 10
import argparse
import csv
import json
import math
import time
import uuid

import paho.mqtt.client as mqtt

HOST = "broker.emqx.io"
PORT = 1883
USER = "rutautp-android-demo"
PASS = "rutautp-demo-2026"

GTFS_DIR = r"app/src/main/assets/gtfs"
UTP = (-8.098247879173792, -79.03818104755645)

METROS_POR_GRADO = 111_320.0


def distancia_metros(lat1, lon1, lat2, lon2):
    dy = (lat2 - lat1) * METROS_POR_GRADO
    dx = (lon2 - lon1) * METROS_POR_GRADO * math.cos(math.radians(lat1))
    return math.sqrt(dx * dx + dy * dy)


def rumbo(lat1, lon1, lat2, lon2):
    dx = (lon2 - lon1) * math.cos(math.radians(lat1))
    dy = lat2 - lat1
    if dx == 0 and dy == 0:
        return -1.0
    h = math.degrees(math.atan2(dx, dy)) % 360.0
    return h


def cargar_rutas():
    """route_id -> dict(linea, shape ordenado, duracion, headway, precio...)."""
    with open(f"{GTFS_DIR}/routes.txt", encoding="utf-8-sig") as f:
        rutas = {r["route_id"]: r for r in csv.DictReader(f)}
    with open(f"{GTFS_DIR}/trips.txt", encoding="utf-8-sig") as f:
        trip_a_ruta, trip_shape = {}, {}
        for t in csv.DictReader(f):
            trip_a_ruta[t["trip_id"]] = t["route_id"]
            trip_shape[t["trip_id"]] = t["shape_id"]
    shapes = {}
    with open(f"{GTFS_DIR}/shapes.txt", encoding="utf-8-sig") as f:
        for s in csv.DictReader(f):
            pts = shapes.setdefault(s["shape_id"], [])
            pts.append((float(s["shape_pt_lat"]), float(s["shape_pt_lon"]), int(s["shape_pt_sequence"])))
    resultado = []
    for trip_id, route_id in trip_a_ruta.items():
        shp = shapes.get(trip_shape.get(trip_id, ""), [])
        if len(shp) < 2:
            continue
        shp.sort(key=lambda p: p[2])
        puntos = [(p[0], p[1]) for p in shp]
        # distancia minima al campus UTP (mismo criterio de cercania que la app)
        d_utp = min(distancia_metros(UTP[0], UTP[1], lat, lon) for lat, lon in puntos)
        resultado.append({
            "route_id": route_id,
            "linea": rutas.get(route_id, {}).get("route_short_name", route_id),
            "puntos": puntos,
            "d_utp": d_utp,
        })
    return resultado


class Vehiculo:
    def __init__(self, ruta, idc):
        self.id = f"DEMO-{ruta['route_id']}-{idc}"
        self.ruta = ruta
        self.puntos = ruta["puntos"]
        # distancias acumuladas por waypoint
        self.acum = [0.0]
        for i in range(1, len(self.puntos)):
            a, b = self.puntos[i - 1], self.puntos[i]
            self.acum.append(self.acum[-1] + distancia_metros(a[0], a[1], b[0], b[1]))
        self.total = self.acum[-1]
        # nace repartido por el corredor (fraccion dorada, como la flota app)
        self.dist = ((idc * 0.6180339887) % 1.0) * self.total
        self.velocidad = 9.0  # m/s

    def avanzar(self, dt):
        self.dist += self.velocidad * dt
        if self.dist >= self.total:  # rebote en el extremo (ida y vuelta)
            self.dist = self.total
            self.velocidad = -self.velocidad
        elif self.dist <= 0:
            self.dist = 0.0
            self.velocidad = -self.velocidad

    def posicion(self):
        # segmento donde cae self.dist
        i = 0
        while i < len(self.acum) - 2 and self.dist > self.acum[i + 1]:
            i += 1
        a, b = self.puntos[i], self.puntos[i + 1]
        f = (self.dist - self.acum[i]) / max(1e-9, self.acum[i + 1] - self.acum[i])
        lat = a[0] + (b[0] - a[0]) * f
        lon = a[1] + (b[1] - a[1]) * f
        adelante = self.velocidad >= 0
        h = rumbo(a[0], a[1], b[0], b[1]) if adelante else rumbo(b[0], b[1], a[0], a[1])
        return lat, lon, h, abs(self.velocidad)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--duracion", type=int, default=300, help="segundos a publicar")
    parser.add_argument("--vehiculos", type=int, default=6, help="cantidad de vehiculos")
    parser.add_argument("--intervalo", type=float, default=2.5, help="segundos entre publicaciones")
    args = parser.parse_args()

    rutas = sorted(cargar_rutas(), key=lambda r: r["d_utp"])[:args.vehiculos]
    if not rutas:
        print("no se pudieron cargar rutas del feed")
        return
    vehiculos = [Vehiculo(ruta, i + 1) for i, ruta in enumerate(rutas)]

    cliente = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2, client_id="simulador-" + uuid.uuid4().hex[:8])
    cliente.username_pw_set(USER, PASS)
    cliente.connect(HOST, PORT, keepalive=30)
    cliente.loop_start()

    print(f"publicando {len(vehiculos)} vehiculos durante {args.duracion}s cada {args.intervalo}s")
    print("lineas:", ", ".join(f"{v.ruta['linea']}({v.id})" for v in vehiculos))

    dt = args.intervalo
    t0 = time.time()
    try:
        while time.time() - t0 < args.duracion:
            for v in vehiculos:
                v.avanzar(dt)
                lat, lon, h, vel = v.posicion()
                payload = {
                    "vehicleId": v.id,
                    "routeId": v.ruta["route_id"],
                    "linea": v.ruta["linea"],
                    "lat": round(lat, 6),
                    "lon": round(lon, 6),
                    "speed": round(vel, 2),
                    "heading": round(h, 1),
                    "timestamp": time.time(),
                }
                cliente.publish(
                    f"rutautp/vehiculos/{v.id}/posicion",
                    json.dumps(payload),
                    qos=1,
                )
                print(f"  {v.id} linea {v.ruta['linea']} lat={payload['lat']:.5f} lon={payload['lon']:.5f} h={payload['heading']}")
            time.sleep(dt)
    except KeyboardInterrupt:
        pass
    finally:
        cliente.loop_stop()
        cliente.disconnect()
        print("fin de la simulacion")


if __name__ == "__main__":
    main()
