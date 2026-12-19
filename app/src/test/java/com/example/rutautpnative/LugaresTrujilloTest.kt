package com.example.rutautpnative

import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.places.DestinoReciente
import com.example.rutautpnative.data.places.LugaresTrujillo
import com.example.rutautpnative.model.CategoriaLugar
import com.example.rutautpnative.model.LugarGuardado
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class LugaresTrujilloTest {
    @Test fun mallSeEncuentraPorSuNombreAnteriorYPorPrefijo() = runBlocking {
        val archivo = File(System.getProperty("rutautp.assets"), "lugares-trujillo.tsv")
        val catalogo = archivo.useLines { LugaresTrujillo(it) }
        for (nombre in listOf("mall", "Mall Plaza", "Mall Aventura", "mallplaza trujillo")) {
            val lugares = catalogo.buscar(nombre, GTFSRepository.coordenadaUTP)
            assertEquals(nombre, "Mall Plaza Trujillo", lugares.first().nombre)
            assertEquals(1, lugares.count { it.nombre == "Mall Plaza Trujillo" })
        }
        assertTrue(catalogo.buscar("   ", GTFSRepository.coordenadaUTP).isEmpty())
    }

    @Test fun elMarcadorDistingueSucursalesYAdmiteTildes() {
        val reciente = DestinoReciente("Café", "", -8.10, -79.04)
        val guardado = LugarGuardado(nombre = "CAFE", direccion = "", categoria = CategoriaLugar.OTRO,
            lat = -8.1001, lon = -79.04)
        assertTrue(reciente.coincide(guardado))
        assertFalse(reciente.coincide(guardado.copy(lat = -8.110)))
        assertFalse(reciente.coincide(guardado.copy(nombre = "Otra tienda")))
    }
}
