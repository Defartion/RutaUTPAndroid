package com.example.rutautpnative.data.routing

import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.google.android.gms.maps.model.LatLng
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

//----Guía a pie para destinos a un paso (CaminataDirecta de iOS 300efc8)----
// Con el destino a RADIO_METROS o menos en línea recta no tiene sentido tomar
// micro: la tarjeta de ruta propone ir caminando.
data class CaminataDirecta(
    /** Del usuario al destino: por las calles de Directions o, sin ellas, recto. */
    val coordenadas: List<LatLng>,
    val metros: Double,
    val segundos: Double,
    /** Sin recorrido disponible, los extremos solo sirven para encuadrar y estimar. */
    val aproximada: Boolean,
    /** Las calles dan un rodeo largo y ningún micro acerca más al destino. */
    val ningunMicroSirve: Boolean = false,
    val usaRedLocal: Boolean = false
) {
    val trazoPeatonal: List<LatLng> get() =
        if (aproximada || coordenadas.size < 4) emptyList() else coordenadas.subList(1, coordenadas.lastIndex)
    val minutos: Int get() = max(1, ceil(segundos / 60).toInt())

    /** En decenas y nunca «0 m», aunque el destino quede a unos pasos. */
    val metrosVisibles: Int get() = max(10, (metros / 10).roundToInt() * 10)

    /** La misma caminata cuando ningún micro ofrece algo mejor. */
    fun sinMicroUtil(): CaminataDirecta = copy(ningunMicroSirve = true)

    companion object {
        /** Destinos a esta distancia en línea recta o menos: mejor a pie. */
        const val RADIO_METROS = 1000.0
        private const val VELOCIDAD_PIE_MS = 1.4

        fun convieneCaminar(origen: LatLng, destino: LatLng): Boolean =
            GTFSRepository.distanciaMetros(origen, destino) <= RADIO_METROS

        fun crear(origen: LatLng, destino: LatLng, ruta: TransitPlanner.Caminata?): CaminataDirecta {
            val puntos = ruta?.puntos.orEmpty()
            if (ruta != null && !ruta.aproximada && puntos.size >= 2 && ruta.metros > 0) {
                return CaminataDirecta(listOf(origen) + puntos + listOf(destino), ruta.metros,
                    ruta.metros / VELOCIDAD_PIE_MS, aproximada = false, usaRedLocal = ruta.usaRedLocal)
            }
            // Sin Directions: la línea recta y un margen por las esquinas.
            val metros = GTFSRepository.distanciaMetros(origen, destino) * 1.25
            return CaminataDirecta(listOf(origen, destino), metros, metros / VELOCIDAD_PIE_MS, aproximada = true)
        }
    }
}
