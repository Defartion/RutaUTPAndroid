package com.example.rutautpnative.data.gtfs

import com.google.android.gms.maps.model.LatLng
import kotlin.math.roundToInt

/** Muestra de Seguridad. El feed no acredita iluminación ni vigilancia. */
object ParaderosIluminados {
    const val MAX_VISIBLES = 24

    fun seleccionar(feed: List<RutaGTFS>, cantidad: Int = MAX_VISIBLES,
                    referencia: LatLng = GTFSRepository.coordenadaUTP): List<ParaderoGTFS> =
        if (cantidad <= 0) emptyList() else Catalogo(feed, referencia).muestra(cantidad)

    /** Se prepara en segundo plano una sola vez por catálogo y referencia. */
    class Catalogo(feed: List<RutaGTFS>, referencia: LatLng) {
        private val porId = feed.flatMap { it.paraderos }.sortedBy { it.id }
            .distinctBy { (it.lat * 1e6).roundToInt() to (it.lon * 1e6).roundToInt() }
        val distancias = porId.associate { it.id to GTFSRepository.distanciaMetros(it.coordinate, referencia) }
        private val orden = compareBy<ParaderoGTFS> { distancias.getValue(it.id) }.thenBy { it.id }
        private val porDistancia = porId.sortedWith(orden)

        // Igual que iOS, ocho próximos a la referencia y el resto distribuido por la red.
        internal fun muestra(cantidad: Int): List<ParaderoGTFS> {
            val cercanos = porDistancia.take(minOf(8, cantidad))
            val ids = cercanos.mapTo(hashSetOf()) { it.id }
            val resto = porId.filterNot { it.id in ids }
            val cupos = minOf(cantidad - cercanos.size, resto.size)
            return cercanos + List(cupos) { resto[it * resto.size / cupos] }
        }

        /** Una búsqueda puede encontrar paraderos fuera de la muestra inicial. */
        fun visibles(consulta: String, radioMetros: Int): List<ParaderoGTFS> {
            val texto = consulta.trim()
            if (texto.isEmpty() && radioMetros == 0) return muestra(MAX_VISIBLES).sortedWith(orden)
            return porDistancia.asSequence()
                .takeWhile { radioMetros == 0 || distancias.getValue(it.id) <= radioMetros }
                .filter { it.nombre.contains(texto, ignoreCase = true) }
                .take(MAX_VISIBLES).toList()
        }
    }
}
