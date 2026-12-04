# render_tira_bus.py
#
# Genera `bus_giros.png`: la tira de 36 fotogramas (6048x168 px) del bus 3D
# que usa el marcador del mapa (`BusEn3D` en Compose / `BusEn3D.swift` en iOS).
#
# Equivalente al `modelo 3D/tira_giros.py` (Blender) del proyecto iOS, pero
# escrito con trimesh + pyglet para no exigir Blender instalado.
#
# Reglas de la tira (compatibles con la app):
#   - Fotograma k corresponde al rumbo k*10 grados, en sentido HORARIO.
#   - Fotograma 0 = bus apuntando al NORTE (camara detras del bus, mirando al
#     norte). El aspecto de tres cuartos sale de la ELEVACION de la camara,
#     no de girarla lateralmente.
#   - Cada fotograma: 168x168 px (render interno a 336 y downscale LANCZOS).
#   - Fondo transparente.
#
# Uso:
#   python render_tira_bus.py            -> genera la tira completa
#   python render_tira_bus.py --test     -> montaje de 4 angulos (calibrar eje)
#
# NOTA: abre una ventana de OpenGL brevemente durante el render (pyglet no
# puede renderizar con ventanas ocultas en varias plataformas).

import io
import math
import sys

import numpy as np
import pyglet
import trimesh
import trimesh.transformations as tf
from PIL import Image

GLB = r"app\src\main\assets\combi_trujillo_lowpoly.glb"
OUT_TIRA = r"C:\Users\Defar\AppData\Local\Temp\opencode\bus_giros.png"
OUT_TEST = r"C:\Users\Defar\AppData\Local\Temp\opencode\test_angles.png"

FOTOGRAMAS = 36
GRADOS = 360.0 / FOTOGRAMAS
TILE = 168          # lado final de cada fotograma
RENDER = 336        # render interno (2x) para antialiasing por downscale
ELEVACION_DEG = 50  # vista de tres cuartos: se logra SUBIENDO la elevacion
FOV_DEG = 30        # angulo de camara (menor = bus mas grande en el tile)


def cargar_bus():
    scene = trimesh.load(GLB)
    if isinstance(scene, trimesh.Scene):
        mesh = scene.to_mesh()
    else:
        mesh = scene
    return mesh, scene


def matriz_vista(centroid, eye):
    """cam_to_world mirando de `eye` a `centroid`, up = +Y."""
    f = centroid - eye
    f = f / np.linalg.norm(f)
    up_world = np.array([0.0, 1.0, 0.0])
    r = np.cross(f, up_world)
    r = r / np.linalg.norm(r)
    u = np.cross(r, f)
    T = np.eye(4)
    T[:3, 0] = r
    T[:3, 1] = u
    T[:3, 2] = -f
    T[:3, 3] = eye
    return T


def main():
    test = "--test" in sys.argv
    mesh, scene = cargar_bus()
    centroid = mesh.bounding_box.centroid

    # Distancia para que el bus (largo 8.4) llene bien el fotograma.
    diag = float(np.linalg.norm(mesh.bounding_box.extents))
    dist = (diag / 2.0) / math.tan(math.radians(FOV_DEG / 2.0)) * 1.05

    el = math.radians(ELEVACION_DEG)
    # Camara base: en el lado +Z, elevada, mirando al centro. El frente del
    # modelo apunta -Z (faros en z=-4.1), asi que desde aqui se ve la
    # TRASERA y la nariz queda "arriba" en pantalla => fotograma 0 = norte.
    eye0 = centroid + np.array([0.0, math.sin(el) * dist, math.cos(el) * dist])
    T0 = matriz_vista(centroid, eye0)

    # El fotograma k muestra el bus con rumbo k*10 en SENTIDO HORARIO visto
    # desde arriba (fotograma 0 = trasera apuntando al norte; 9 = nariz a la
    # derecha/este; 18 = frente; 27 = nariz a la izquierda). Calibrado
    # numericamente contra los faros del GLB (ver calibrar_numericamente.py).
    angulos = [0, 90, 180, 270] if test else list(range(0, 360, int(GRADOS)))
    size = RENDER if not test else 448

    scene.camera.fov = np.array([FOV_DEG, FOV_DEG])
    scene.camera.resolution = np.array([size, size])
    scene.camera_transform = T0

    conf = pyglet.gl.Config(double_buffer=True, depth_size=24, alpha_size=8)

    from trimesh.viewer.windowed import SceneViewer
    window = SceneViewer(
        scene,
        start_loop=False,
        visible=True,          # pyglet no renderiza con ventana oculta
        resolution=(size, size),
        caption="tira_giros",
        window_conf=conf,
        background=(0.0, 0.0, 0.0, 0.0),
    )

    # Ciclo dummy de calentamiento INCLUYENDO una captura: el primer
    # on_draw sube los vertex lists y el primer save_image puede salir
    # vacio/oscuro; con esto el pipeline ya esta caliente para el frame 0.
    for _ in range(4):
        pyglet.clock.tick()
        window.switch_to()
        window.dispatch_events()
        window.dispatch_event("on_draw")
        window.flip()
    _dummy = io.BytesIO()
    window.save_image(_dummy)

    tiles = []
    for i, a in enumerate(angulos):
        # El on_draw usa scene.camera_transform (matriz camara->mundo).
        # Orbitar la camara +a alrededor del bus => el bus aparece girando
        # -a... con esta camara (nariz -Z, frente alejandose) el resultado
        # verificado NUMERICAMENTE es dir(k) = 10*k horario exacto:
        # frame 0 = norte, 9 = este, 18 = sur, 27 = oeste (calibrado con
        # calibrar_numericamente.py: frente del GLB = -Z por los faros).
        T = tf.rotation_matrix(math.radians(a), [0, 1, 0], centroid) @ T0
        window.scene.camera_transform = T
        # Varios ciclos de draw para asegurar el framebuffer actualizado.
        img = None
        for tick in range(3):
            pyglet.clock.tick()
            window.switch_to()
            window.dispatch_events()
            window.dispatch_event("on_draw")
            window.flip()
            if tick == 2:
                buf = io.BytesIO()
                window.save_image(buf)
                buf.seek(0)
                img = Image.open(buf).convert("RGBA")
        tiles.append(img)
        print(f"fotograma {i + 1}/{len(angulos)} (rumbo {a})")
    window.close()

    if test:
        sheet = Image.new("RGBA", (size * len(tiles), size), (90, 90, 90, 255))
        for i, t in enumerate(tiles):
            sheet.paste(t, (size * i, 0))
        sheet.save(OUT_TEST)
        print("montaje:", OUT_TEST)
        return

    # Downscale 336 -> 168 con LANCZOS y concatena la tira 6048x168.
    tira = Image.new("RGBA", (TILE * FOTOGRAMAS, TILE), (0, 0, 0, 0))
    for i, t in enumerate(tiles):
        tira.paste(t.resize((TILE, TILE), Image.LANCZOS), (i * TILE, 0))
    tira.save(OUT_TIRA)
    print("tira:", OUT_TIRA, tira.size)


if __name__ == "__main__":
    main()
