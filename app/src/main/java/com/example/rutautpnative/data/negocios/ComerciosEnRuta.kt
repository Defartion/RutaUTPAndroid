package com.example.rutautpnative.data.negocios

import com.example.rutautpnative.data.geo.PolylineMatching
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.IndiceBusquedaRuta
import com.example.rutautpnative.data.places.PlacesService.Sugerencia
import com.example.rutautpnative.model.CategoriaNegocio
import com.example.rutautpnative.model.Negocio
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.abs

/** Los lugares de los mapas nunca heredan una oferta del catálogo. */
internal data class LocalRuta(
    val lugar: Sugerencia,
    val actividad: String = "",
    val google: Boolean = false,
    val idGoogle: String? = null
) {
    val id = "${lugar.nombre}|${lugar.lat}|${lugar.lon}"
    val categoria = clasificar(lugar.nombre, actividad)
}

internal fun clasificar(nombre: String, actividad: String): CategoriaNegocio {
    val texto = IndiceBusquedaRuta.normalizar(nombre)
    fun contiene(vararg palabras: String) = palabras.any { it in texto }
    return when {
        contiene("pollo", "polleria", "brasa", "broaster", "rostiz") -> CategoriaNegocio.POLLERIA
        contiene("cevich", "cebich", "marisc", "pescad") -> CategoriaNegocio.CEVICHERIA
        contiene("chifa", "wok") -> CategoriaNegocio.CHIFA
        contiene("pizz") -> CategoriaNegocio.PIZZA
        contiene("burger", "hamburg", "sangu", "sandwich") -> CategoriaNegocio.BURGER
        contiene("helad", "gelat", "ice cream", "frozen") || actividad == "ice_cream" -> CategoriaNegocio.HELADERIA
        contiene("jugo", "juguer", "smoothie", "batido") -> CategoriaNegocio.JUGUERIA
        contiene("salchipapa") -> CategoriaNegocio.SALCHIPAPAS
        contiene("empanad") -> CategoriaNegocio.EMPANADAS
        contiene("panader", "pasteler", "bakery", "dulceria", "tortas") ||
            actividad == "bakery" || actividad == "pastry" -> CategoriaNegocio.PANADERIA
        contiene("cafe", "coffee", "starbucks") || actividad == "cafe" || actividad == "coffee" -> CategoriaNegocio.CAFETERIA
        else -> CategoriaNegocio.MENU
    }
}

internal data class EnRuta<T>(val dato: T, val punto: LatLng, val desvio: Double, val avance: Double)

// La proyección sobre segmentos se calcula una sola vez por itinerario, nunca al hacer zoom.
internal suspend fun <T> cercanosAlTrazo(
    ruta: List<LatLng>, datos: List<T>, radio: Double, posicion: (T) -> LatLng
): List<EnRuta<T>> {
    if (ruta.size < 2 || datos.isEmpty()) return emptyList()
    // Margen conservador para ambos ejes a la latitud de Trujillo.
    val margen = radio / 100_000.0
    val lat = (ruta.minOf { it.latitude } - margen)..(ruta.maxOf { it.latitude } + margen)
    val lon = (ruta.minOf { it.longitude } - margen)..(ruta.maxOf { it.longitude } + margen)
    val contexto = currentCoroutineContext()
    return datos.mapNotNull { dato ->
        contexto.ensureActive()
        val punto = posicion(dato)
        if (punto.latitude !in lat || punto.longitude !in lon) return@mapNotNull null
        val p = PolylineMatching.proyectarEnShape(punto, ruta) ?: return@mapNotNull null
        if (p.distanciaM > radio) null else EnRuta(dato, punto, p.distanciaM, p.fraccion)
    }.sortedWith(compareBy({ it.desvio }, { it.avance }))
}

internal data class ComerciosVisibles(val ofertas: List<Negocio>, val locales: List<LocalRuta>)

// Mismos límites y escala que refrescarNegociosEnMapa en iOS. Reservar
// además los puntos de subida y bajada para que se sigan pudiendo tocar.
internal fun comerciosVisibles(
    area: LatLngBounds, ofertas: List<EnRuta<Negocio>>, locales: List<EnRuta<LocalRuta>>,
    protegidos: List<LatLng>, ofertaAbierta: String?, localAbierto: String?
): ComerciosVisibles {
    val alto = abs(area.northeast.latitude - area.southwest.latitude)
    val separacion = (alto * 111_320 / 9).coerceIn(90.0, 2500.0)
    val ocupados = mutableListOf<LatLng>()
    fun libre(punto: LatLng, minimo: Double) = area.contains(punto) &&
        protegidos.none { GTFSRepository.distanciaMetros(it, punto) < separacion * .55 } &&
        ocupados.none { GTFSRepository.distanciaMetros(it, punto) < minimo }
    val promociones = mutableListOf<Negocio>()
    val comercios = mutableListOf<LocalRuta>()
    fun <T> elegir(datos: List<EnRuta<T>>, limite: Int, minimo: Double, salida: MutableList<T>, abierto: (T) -> Boolean) {
        val seleccionado = datos.firstOrNull { abierto(it.dato) }
        if (seleccionado != null) {
            salida += seleccionado.dato
            ocupados += seleccionado.punto
        }
        for (lugar in datos) {
            if (salida.size >= limite) break
            if (lugar !== seleccionado && libre(lugar.punto, minimo)) {
                salida += lugar.dato
                ocupados += lugar.punto
            }
        }
    }
    elegir(ofertas, 2, separacion, promociones) { it.id == ofertaAbierta }
    if (alto < .03) elegir(locales, 18, separacion * .8, comercios) { it.id == localAbierto }
    return ComerciosVisibles(promociones, comercios)
}
