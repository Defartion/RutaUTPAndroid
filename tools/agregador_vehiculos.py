# agregador_vehiculos.py — mini-backend de demostracion (Fase 6, modo REAL).
#
# Hace el trabajo esencial del `rutautp_backend` del repo iOS: consume las
# observaciones anonimas que publican los pasajeros a bordo
# (rutautp/observaciones/...) y estima el VEHICULO por linea, publicandolo en
# rutautp/vehiculos/{vehicleId}/posicion, que es el topico que la app consume
# en vivo (Fase 6).
#
# Con este agregador corriendo, NO hace falta simulacion: cualquier pasajero
# con "Ayudar con ubicaciones" activado que suba a un micro real hace que el
# vehiculo aparezca en el mapa de todos (incluido el suyo).
#
# Reglas del demo (el backend real es mas estricto):
#   - Un vehiculo por LINEA (el backend real distingue varios buses de la
#     misma linea por clustering; para el demo basta uno).
#   - Posicion = media de las observaciones de los ultimos ~12 s, con
#     heading/speed de la mas reciente.
#   - El vehiculo desaparece solo: la app expulsa lo que no se actualiza en
#     45 s (cuando el pasajero se baja, las observaciones cesan).
#
# Uso:
#   python agregador_vehiculos.py            (corre indefinidamente)
#   python agregador_vehiculos.py --duracion 1800    (auto-detenerse)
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

VENTANA_MEDIA_S = 12.0     # ventana para promediar posiciones
INTERVALO_PUBLICACION_S = 4.0

GTFS_DIR = r"app/src/main/assets/gtfs"
METROS_POR_GRADO = 111_320.0


def _distancia_punto_segmento(plat, plon, alat, alon, blat, blon):
    """Distancia (m) del punto P al segmento AB, plano equirectangular."""
    fax = math.cos(math.radians(alat))
    px, py = plon * fax, plat
    ax, ay = alon * fax, alat
    bx, by = blon * fax, blat
    dx, dy = bx - ax, by - ay
    l2 = dx * dx + dy * dy
    t = 0.0 if l2 == 0 else ((px - ax) * dx + (py - ay) * dy) / l2
    t = max(0.0, min(1.0, t))
    return math.hypot(px - (ax + t * dx), py - (ay + t * dy)) * METROS_POR_GRADO


def _cargar_shapes():
    """route_id -> shape decimado [(lat, lon), ...] para validar off_route."""
    with open(f"{GTFS_DIR}/trips.txt", encoding="utf-8-sig") as f:
        filas = list(csv.DictReader(f))   # una sola lectura: reusarla, no re-abrir el lector
        trip_shape = {t["trip_id"]: t["shape_id"] for t in filas}
        trip_ruta = {t["trip_id"]: t["route_id"] for t in filas}
    shapes = {}
    with open(f"{GTFS_DIR}/shapes.txt", encoding="utf-8-sig") as f:
        for s in csv.DictReader(f):
            shapes.setdefault(s["shape_id"], []).append(
                (float(s["shape_pt_lat"]), float(s["shape_pt_lon"]), int(s["shape_pt_sequence"])))
    resultado = {}
    for trip_id, route_id in trip_ruta.items():
        pts = shapes.get(trip_shape.get(trip_id, ""), [])
        if len(pts) >= 2:
            pts.sort(key=lambda p: p[2])
            decimado = [p for i, p in enumerate(pts) if i % 8 == 0] + [pts[-1]]
            resultado[route_id] = [(p[0], p[1]) for p in decimado]
    return resultado


class Agregador:
    def __init__(self, cuenta_extra_demo=False):
        # routeId -> lista de observaciones recientes
        #   {ts, lat, lon, speed, heading, linea}
        self.observaciones = {}
        # principal -> (routeId, ultima_vez) — para el chequeo "esta a bordo"
        self.abordo = {}
        # (vehicleId, state) -> {principal: ts} — reportes de ocupacion
        self.reportes_ocupacion = {}
        # (principal, vehicleId) -> ts — rate limit de reportes (30 s)
        self.rate_limit = {}
        self.cuenta_extra_demo = cuenta_extra_demo
        self.publicados = {}   # routeId -> ts del ultimo vehiculo publicado
        #----Cambios de ruta (Fase 8)----
        self.shapes = None     # se cargan lazy al primer reporte
        self.reportes_cambio = {}   # (routeId, reason, zona) -> {principal: ts}
        self.rate_cambios = {}      # (principal, routeId) -> ts (30 s)

    def registrar(self, topic, payload):
        partes = topic.split("/")
        try:
            obs = json.loads(payload)
        except Exception:
            return
        route_id = obs.get("routeId") or ""
        if not route_id:
            return
        ahora = time.time()
        self.observaciones.setdefault(route_id, []).append({
            "ts": float(obs.get("timestamp", ahora)),
            "lat": float(obs["lat"]),
            "lon": float(obs["lon"]),
            "speed": float(obs.get("speed", -1)),
            "heading": float(obs.get("heading", -1)),
            "linea": str(obs.get("linea", "")),
            "recibido": ahora,
        })
        # Solo las observaciones de la baliza llevan principal en el topic:
        # rutautp/observaciones/{principal}/{sesion}/posicion
        if len(partes) >= 4 and partes[0] == "rutautp" and partes[1] == "observaciones":
            self.abordo[partes[2]] = (route_id, ahora)
        print(f"[obs] linea {obs.get('linea')} ruta {route_id} "
              f"lat={obs['lat']:.5f} lon={obs['lon']:.5f} "
              f"speed={obs.get('speed')} h={obs.get('heading')}")

    #----Ocupacion (Fase 7): reportes -> recibo + snapshot----
    def reporte_ocupacion(self, cliente, topic, payload):
        partes = topic.split("/")   # rutautp/ocupacion/{principal}/reporte
        principal = partes[2] if len(partes) >= 4 else "?"
        try:
            rep = json.loads(payload)
        except Exception:
            return
        ahora = time.time()
        vehicle_id = str(rep.get("vehicleId", ""))
        estado = str(rep.get("state", ""))
        request_id = str(rep.get("requestId", ""))
        # Reporte del viaje (Fase 9): llega con routeId (la línea declarada en
        # "¿Ya subiste?") y sin vehicleId; usa la MISMA clave de bus que publica
        # el agregador para que ambos tipos de reporte se corroboren entre si.
        route_id = str(rep.get("routeId") or "")
        if route_id and not vehicle_id:
            vehicle_id = f"V-{route_id}"
        route_id = route_id or (vehicle_id[2:] if vehicle_id.startswith("V-") else "")

        def recibo(aceptado, code):
            mensaje = {
                "schemaVersion": 1,
                "requestId": request_id,
                "accepted": aceptado,
                "code": code,
            }
            cliente.publish(f"rutautp/ocupacion/{principal}/recibo",
                            json.dumps(mensaje), qos=1)
            print(f"[ocp] recibo {principal} {vehicle_id}/{estado}: {code}")

        if estado not in ("empty", "space", "full"):
            recibo(False, "invalid")
            return
        # El bus debe seguir "vivo" (publicacion reciente del agregador).
        if ahora - self.publicados.get(route_id, -999) > 45:
            recibo(False, "unavailable")
            return
        # Quien reporta debe estar a bordo: observacion reciente de esa ruta.
        info = self.abordo.get(principal)
        if info is None or info[0] != route_id or ahora - info[1] > 30:
            recibo(False, "not_onboard")
            return
        # Rate limit: 30 s entre reportes del mismo usuario al mismo bus.
        clave_rl = (principal, vehicle_id)
        ultimo = self.rate_limit.get(clave_rl, -999)
        if ahora - ultimo < 30:
            recibo(False, "rate_limit")
            return
        self.rate_limit[clave_rl] = ahora

        # Registra la cuenta. La confirmacion exige >= 2 cuentas distintas
        # (misma regla que el backend real). Con --cuenta-extra-demo se
        # agrega una segunda cuenta sintetica para poder probar solo.
        clave = (vehicle_id, estado)
        cuentas = self.reportes_ocupacion.setdefault(clave, {})
        cuentas[principal] = ahora
        if self.cuenta_extra_demo and len(cuentas) < 2:
            cuentas["demo-cuenta-2"] = ahora
            print("[ocp] (cuenta demo agregada para poder confirmar en solitario)")

        vivas = {p: t for p, t in cuentas.items() if ahora - t <= 180}
        if vivas:
            self.reportes_ocupacion[clave] = vivas
        confirmado = len(vivas) >= 2
        recibo(True, "confirmed" if confirmado else "pending")

    #----Cambios de ruta (Fase 8): reportes -> recibo + snapshot----
    def reporte_cambio(self, cliente, topic, payload):
        partes = topic.split("/")   # rutautp/cambios/{principal}/reporte
        principal = partes[2] if len(partes) >= 4 else "?"
        try:
            rep = json.loads(payload)
        except Exception:
            return
        ahora = time.time()
        route_id = str(rep.get("routeId", ""))
        reason = str(rep.get("reason", ""))
        request_id = str(rep.get("requestId", ""))
        try:
            lat = float(rep.get("lat"))
            lon = float(rep.get("lon"))
        except (TypeError, ValueError):
            return
        place = str(rep.get("place", ""))[:120]

        def recibo(aceptado, code):
            cliente.publish(
                f"rutautp/cambios/{principal}/recibo",
                json.dumps({"schemaVersion": 1, "requestId": request_id,
                            "accepted": aceptado, "code": code}),
                qos=1)
            print(f"[cambio] recibo {principal} {route_id}/{reason}: {code}")

        if reason not in ("works", "closure", "detour"):
            recibo(False, "invalid")
            return

        # off_route: el punto debe caer cerca del trazado REAL de la linea
        # (<= 150 m del shape del feed).
        if self.shapes is None:
            self.shapes = _cargar_shapes()
        shape = self.shapes.get(route_id)
        if shape is None:
            recibo(False, "off_route")
            return
        dist = min(
            _distancia_punto_segmento(lat, lon, shape[i][0], shape[i][1],
                                      shape[i + 1][0], shape[i + 1][1])
            for i in range(len(shape) - 1)
        )
        if dist > 150:
            recibo(False, "off_route")
            return

        # rate_limit: 30 s entre reportes del mismo usuario a la misma ruta.
        clave_rl = (principal, route_id)
        if ahora - self.rate_cambios.get(clave_rl, -999) < 30:
            recibo(False, "rate_limit")
            return
        self.rate_cambios[clave_rl] = ahora

        # Zona: celda de ~150 m (misma celda = misma zona para confirmar).
        zona = f"{round(lat / 0.00135):.0f}_{round(lon / 0.00135):.0f}"
        clave = (route_id, reason, zona)
        grupo = self.reportes_cambio.setdefault(
            clave, {"cuentas": {}, "lat": lat, "lon": lon, "place": place}
        )
        grupo["cuentas"][principal] = ahora
        grupo["lat"], grupo["lon"], grupo["place"] = lat, lon, place
        if self.cuenta_extra_demo and len(grupo["cuentas"]) < 2:
            grupo["cuentas"]["demo-cuenta-2"] = ahora

        vivas = {p: t for p, t in grupo["cuentas"].items() if ahora - t <= 910}
        if vivas:
            grupo["cuentas"] = vivas
        confirmado = len(vivas) >= 2
        recibo(True, "confirmed" if confirmado else "pending")

    def publicar_snapshot_cambios(self, cliente):
        ahora = time.time()
        alertas = []
        for (route_id, reason, zona), grupo in list(self.reportes_cambio.items()):
            vivas = {p: t for p, t in grupo["cuentas"].items() if ahora - t <= 910}
            if not vivas:
                self.reportes_cambio.pop((route_id, reason, zona), None)
                continue
            grupo["cuentas"] = vivas
            if len(vivas) < 2:
                continue   # sin confirmar: no entra al snapshot
            actualizado = max(vivas.values())
            # Id estable para que el cliente deduplique entre snapshots.
            alertas.append({
                "id": f"{route_id}-{reason}-{zona}",
                "routeId": route_id,
                "reason": reason,
                "lat": grupo["lat"],
                "lon": grupo["lon"],
                "place": grupo["place"],
                "confirmations": len(vivas),
                "expiresAt": actualizado + 900,   # 15 min (<= 910 del cliente)
            })
        # LATIDO SIEMPRE (leccion de la Fase 7): el cliente exige snapshot
        # fresco cada <= 20 s para considerar el canal listo.
        cliente.publish(
            "rutautp/cambios/estado",
            json.dumps({"schemaVersion": 1, "timestamp": ahora, "alerts": alertas}),
            qos=1)
        if alertas:
            print(f"[cambio] snapshot: {len(alertas)} alerta(s) confirmada(s)")

    def publicar_snapshot_ocupacion(self, cliente):
        ahora = time.time()
        buses = []
        for (vehicle_id, estado), cuentas in list(self.reportes_ocupacion.items()):
            vivas = {p: t for p, t in cuentas.items() if ahora - t <= 180}
            if not vivas:
                self.reportes_ocupacion.pop((vehicle_id, estado), None)
                continue
            if len(vivas) < 2:
                continue   # sin confirmar: no entra al snapshot
            actualizado = max(vivas.values())
            buses.append({
                "vehicleId": vehicle_id,
                "state": estado,
                "confirmations": len(vivas),
                "updatedAt": actualizado,
                "expiresAt": actualizado + 180,
            })
        # LATIDO SIEMPRE: el cliente (app iOS/Android) exige un snapshot
        # fresco cada <= 20 s para considerar el canal "listo", aunque la
        # lista venga vacia. Sin esto los botones de ocupacion quedan
        # deshabilitados aunque la conexion este perfecta.
        cliente.publish(
            "rutautp/ocupacion/estado",
            json.dumps({"schemaVersion": 1, "timestamp": ahora, "buses": buses}),
            qos=1,
        )
        if buses:
            print(f"[ocp] snapshot: {len(buses)} buses "
                  f"({', '.join(b['vehicleId'] + '/' + b['state'] for b in buses)})")
        else:
            print("[ocp] latido: sin lecturas confirmadas todavia")

    def publicar_vehiculos(self, cliente):
        ahora = time.time()
        for route_id, lista in list(self.observaciones.items()):
            # descarta lo viejo
            recientes = [o for o in lista if ahora - o["recibido"] <= VENTANA_MEDIA_S]
            self.observaciones[route_id] = recientes
            if not recientes:
                self.observaciones.pop(route_id, None)
                continue

            # media de posiciones (reduce el ruido GPS), lo mas reciente manda
            # en heading/speed (la direccion de un bus en movimiento).
            lat = sum(o["lat"] for o in recientes) / len(recientes)
            lon = sum(o["lon"] for o in recientes) / len(recientes)
            mas_reciente = max(recientes, key=lambda o: o["recibido"])
            vehicle_id = f"V-{route_id}"

            mensaje = {
                "vehicleId": vehicle_id,
                "routeId": route_id,
                "linea": mas_reciente["linea"],
                "lat": round(lat, 6),
                "lon": round(lon, 6),
                "speed": round(mas_reciente["speed"], 2),
                "heading": round(mas_reciente["heading"], 1),
                "timestamp": ahora,
            }
            cliente.publish(
                f"rutautp/vehiculos/{vehicle_id}/posicion",
                json.dumps(mensaje),
                qos=1,
            )
            # marca el bus como "vivo" para el chequeo `unavailable` de ocupacion
            self.publicados[route_id] = ahora
            print(f"[veh] {vehicle_id} linea {mas_reciente['linea']} "
                  f"lat={mensaje['lat']:.5f} lon={mensaje['lon']:.5f} "
                  f"({len(recientes)} obs recientes)")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--duracion", type=int, default=0, help="segundos (0 = indefinido)")
    parser.add_argument("--cuenta-extra-demo", action="store_true",
                        help="agrega una segunda cuenta sintetica a los reportes "
                             "de ocupacion para poder confirmar en solitario "
                             "(el backend real exige dos personas)")
    args = parser.parse_args()

    agregador = Agregador(cuenta_extra_demo=args.cuenta_extra_demo)

    cliente = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2,
                          client_id="agregador-" + uuid.uuid4().hex[:8])
    cliente.username_pw_set(USER, PASS)

    def on_connect(client, userdata, flags, rc, properties=None):
        print(f"[agregador] conectado ({rc}); escuchando observaciones, ocupacion y cambios...")
        client.subscribe("rutautp/observaciones/#", qos=1)
        client.subscribe("rutautp/ocupacion/+/reporte", qos=1)
        client.subscribe("rutautp/cambios/+/reporte", qos=1)

    def on_message(client, userdata, msg):
        texto = msg.payload.decode("utf-8", "replace")
        if msg.topic.startswith("rutautp/ocupacion/"):
            agregador.reporte_ocupacion(client, msg.topic, texto)
        elif msg.topic.startswith("rutautp/cambios/"):
            agregador.reporte_cambio(client, msg.topic, texto)
        else:
            agregador.registrar(msg.topic, texto)

    cliente.on_connect = on_connect
    cliente.on_message = on_message
    cliente.connect(HOST, PORT, keepalive=30)
    cliente.loop_start()

    t0 = time.time()
    try:
        while True:
            time.sleep(INTERVALO_PUBLICACION_S)
            agregador.publicar_vehiculos(cliente)
            agregador.publicar_snapshot_ocupacion(cliente)
            agregador.publicar_snapshot_cambios(cliente)
            if args.duracion and time.time() - t0 >= args.duracion:
                print("[agregador] duracion alcanzada, deteniendo")
                break
    except KeyboardInterrupt:
        pass
    finally:
        cliente.loop_stop()
        cliente.disconnect()
        print("[agregador] detenido")


if __name__ == "__main__":
    main()
