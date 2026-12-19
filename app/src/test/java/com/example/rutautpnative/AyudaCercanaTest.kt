package com.example.rutautpnative

import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.places.PlacesService
import com.example.rutautpnative.data.places.PlacesService.CategoriaAyuda
import com.example.rutautpnative.data.places.PlacesService.LugarAyuda
import com.google.android.gms.maps.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AyudaCercanaTest {
    @Test fun directorioCubreLasTresCategoriasSinRedNiClaveWeb() {
        val assets = File(requireNotNull(System.getProperty("rutautp.assets")))
        val catalogo = PlacesService.leerDirectorioAyuda(File(assets, "ayuda-trujillo.json").readText())
        for (centro in listOf(GTFSRepository.coordenadaUTP, LatLng(-8.109, -79.027))) {
            for (categoria in CategoriaAyuda.entries) {
                val lugares = PlacesService.filtrarAyuda(catalogo.getValue(categoria), categoria, centro)
                assertTrue(lugares.size in 1..20)
                val metros = lugares.map { GTFSRepository.distanciaMetros(centro, LatLng(it.lat, it.lon)) }
                assertEquals(metros.sorted(), metros)
                assertTrue(metros.all { it <= categoria.radioMetros })
            }
        }
    }

    @Test fun noMuestraDuplicadosComerciosNiPuntosLejanosComoBomberos() {
        val centro = LatLng(-8.109, -79.027)
        val estacion = LugarAyuda("Bomberos", "", -8.11, -79.027)
        val lugares = listOf(
            estacion.copy(nombre = "Extintores Bomberos", lat = -8.109),
            estacion.copy(lat = -8.1101),
            estacion.copy(lat = -9.0),
            estacion
        )
        assertEquals(listOf(estacion), PlacesService.filtrarAyuda(lugares, CategoriaAyuda.BOMBEROS, centro))
    }
}
