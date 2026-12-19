package com.example.rutautpnative

import com.example.rutautpnative.data.directions.RedPeatonal
import com.example.rutautpnative.data.places.BusquedaLocalDestinos
import com.example.rutautpnative.data.places.PlacesService.Sugerencia
import com.example.rutautpnative.data.routing.CaminataDirecta
import com.google.android.gms.maps.model.LatLng
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RedPeatonalTest {
    // Calle en L: dos cuadras de aproximadamente 110 m cada una.
    private fun esquina(): RedPeatonal {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeBytes("RTP1")
            intArrayOf(3, 4, 10_000,
                -81_000_000, -81_000_000, -80_990_000,
                -790_400_000, -790_390_000, -790_390_000,
                0, 1, 3, 4, 1, 0, 2, 1).forEach(out::writeInt)
        }
        return RedPeatonal(bytes.toByteArray().inputStream())
    }

    @Test fun aMediaCuadraDoblaPorLaEsquina() = runBlocking {
        val ruta = requireNotNull(esquina().ruta(LatLng(-8.1000, -79.0395), LatLng(-8.0995, -79.0390)))
        assertTrue(ruta.usaRedLocal)
        assertEquals(LatLng(-8.10, -79.039), ruta.puntos[1])
        assertTrue(ruta.distanciaMetros in 109..112)
    }

    @Test fun mismaCuadraSinRodeo() = runBlocking {
        val ruta = requireNotNull(esquina().ruta(LatLng(-8.10, -79.0392), LatLng(-8.10, -79.0397)))
        assertEquals(2, ruta.puntos.size)
        assertTrue(ruta.distanciaMetros in 54..56)
    }

    @Test fun sinCoberturaNoSeDibujaUnaDiagonal() = runBlocking {
        val origen = LatLng(-8.10, -79.04)
        val destino = LatLng(-8.105, -79.045)
        val resultado = esquina().ruta(origen, destino)
        assertNull(resultado)
        val directa = CaminataDirecta.crear(origen, destino, null)
        assertTrue(directa.aproximada)
        assertTrue(directa.trazoPeatonal.isEmpty())
    }

    @Test fun destinoExactoPrimeroYSinDuplicados() {
        val playa = Sugerencia("Huanchaco", "", -8.0825, -79.1197)
        val otro = Sugerencia("Avenida Huanchaco", "", -8.10, -79.04)
        val resultados = BusquedaLocalDestinos.frecuentes(" HUANCHÁCO ", listOf(otro, playa, playa))
        assertEquals(listOf(playa, otro), resultados)
    }
}
