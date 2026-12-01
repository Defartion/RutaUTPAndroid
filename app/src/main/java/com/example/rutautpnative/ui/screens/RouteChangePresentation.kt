package com.example.rutautpnative.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.IndiceBusquedaRuta
import com.example.rutautpnative.data.tracking.RouteChangesService.AlertaCambio
import com.example.rutautpnative.data.tracking.RouteChangesService.MotivoCambio
import com.example.rutautpnative.ui.idioma.L

internal fun etiquetaMotivo(m: MotivoCambio): String = when (m) {
    MotivoCambio.OBRAS -> L.t("Obras en la vía", "Roadworks")
    MotivoCambio.CIERRE -> L.t("Vía cerrada", "Road closed")
    MotivoCambio.DESVIO -> L.t("Desvío de ruta", "Route detour")
    MotivoCambio.TRAFICO -> L.t("Tráfico intenso", "Heavy traffic")
    MotivoCambio.CHOQUE -> L.t("Choque en la vía", "Crash on the road")
}

internal fun iconoMotivo(m: MotivoCambio) = when (m) {
    MotivoCambio.OBRAS -> Icons.Filled.Construction
    MotivoCambio.CIERRE -> Icons.Filled.Block
    MotivoCambio.DESVIO -> Icons.Filled.AltRoute
    MotivoCambio.TRAFICO -> Icons.Filled.Traffic
    MotivoCambio.CHOQUE -> Icons.Filled.Warning
}

internal fun colorMotivo(m: MotivoCambio): Color = when (m) {
    MotivoCambio.OBRAS -> Color(0xFF7A5C00)
    MotivoCambio.CIERRE -> Color(0xFFB42330)
    MotivoCambio.DESVIO -> Color(0xFF075DB5)
    MotivoCambio.TRAFICO -> Color(0xFF6D3FB8)
    MotivoCambio.CHOQUE -> Color(0xFFB4470B)
}

/** Avisos en el mapa sin ruta ni viaje: el mismo máximo de incidencias
 *  simuladas del backend, para que la presentación se vea entera. */
internal const val MAXIMO_AVISOS_SIN_RUTA = 100

internal fun agruparAvisos(avisos: List<AlertaCambio>): List<List<AlertaCambio>> {
    val grupos = mutableListOf<MutableList<AlertaCambio>>()
    for (aviso in avisos) {
        val grupo = grupos.firstOrNull { grupo ->
            val base = grupo.first()
            val distancia = GTFSRepository.distanciaMetros(base.coordenada, aviso.coordenada)
            base.reason == aviso.reason && (distancia <= 60 || distancia <= 500 &&
                IndiceBusquedaRuta.normalizar(base.place) == IndiceBusquedaRuta.normalizar(aviso.place))
        }
        if (grupo == null) grupos.add(mutableListOf(aviso))
        else if (grupo.size < 60) grupo.add(aviso)
    }
    return grupos
}
