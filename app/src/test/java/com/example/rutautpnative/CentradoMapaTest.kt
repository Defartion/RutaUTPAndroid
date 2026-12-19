package com.example.rutautpnative

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import com.example.rutautpnative.ui.screens.mapa.ControlCamaraMapa
import com.example.rutautpnative.ui.screens.mapa.esperaRestanteGuia
import com.example.rutautpnative.data.routing.TransitPlanner
import com.example.rutautpnative.ui.screens.mapa.MapaViewModel
import com.example.rutautpnative.ui.screens.mapa.PosicionMapa
import com.example.rutautpnative.ui.screens.mapa.ServiciosMapa
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CentradoMapaTest {
    private val store = ViewModelStore()
    private val dispatcher = StandardTestDispatcher()
    private val ubicacion = LatLng(-8.109, -79.027)
    private val movimientos = mutableListOf<LatLng>()

    @Before fun preparar() = Dispatchers.setMain(dispatcher)
    @After fun cerrar() {
        try {
            val trabajo = store["mapa"]?.viewModelScope?.coroutineContext?.job
            store.clear()
            // La preparación del catálogo en Default puede volver a Main
            // tras la cancelación. Esperar su cierre antes de retirar Main.
            if (trabajo != null) runTest(dispatcher) { trabajo.join() }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun mapa(duracionMs: Long = 0L, localizar: suspend (Long) -> PosicionMapa?): MapaViewModel {
        val servicios = ServiciosMapa(
            rutas = { emptyList() }, cercanas = { _, _ -> emptyList() }, proveedor = { null },
            institucional = { false }, utpPendiente = { false }, falloCatalogo = { false },
            reloj = { dispatcher.scheduler.currentTime }, localizar = localizar,
            caminar = TransitPlanner.CaminatasReales { _, _ -> null }
        )
        val camara = object : ControlCamaraMapa {
            override suspend fun centrar(punto: LatLng, zoom: Float) {
                movimientos += punto
                delay(duracionMs)
            }
            override suspend fun encuadrar(puntos: List<LatLng>) { movimientos += puntos }
        }
        return MapaViewModel(servicios, camara).also { store.put("mapa", it) }
    }

    @Test fun laFlechaVuelveACentrarAunqueLaPersonaNoSeMueva() = runTest(dispatcher) {
        var lecturas = 0
        val vm = mapa {
            lecturas++
            PosicionMapa(ubicacion, testScheduler.currentTime)
        }
        vm.recenterOnUser()
        runCurrent()
        vm.recenterOnUser()
        runCurrent()
        advanceTimeBy(21_000)
        vm.recenterOnUser()
        runCurrent()
        assertEquals(2, lecturas)
        assertEquals(listOf(ubicacion, ubicacion, ubicacion), movimientos)
    }

    @Test fun toquesSeguidosNoReinicianLaAnimacionYUnGestoPermiteVolverACentrar() = runTest(dispatcher) {
        val vm = mapa(duracionMs = 500) { PosicionMapa(ubicacion, testScheduler.currentTime) }
        repeat(10) {
            vm.recenterOnUser()
            advanceTimeBy(20)
        }
        assertEquals(listOf(ubicacion), movimientos)
        vm.interrumpirRecorridoAutomatico()
        vm.recenterOnUser()
        advanceTimeBy(501)
        assertEquals(listOf(ubicacion, ubicacion), movimientos)
    }

    @Test fun unGestoEvitaQueLaLecturaPendienteMuevaElMapa() = runTest(dispatcher) {
        val vm = mapa {
            delay(500)
            PosicionMapa(ubicacion, testScheduler.currentTime)
        }
        vm.recenterOnUser()
        runCurrent()
        vm.interrumpirRecorridoAutomatico()
        advanceTimeBy(501)
        assertTrue(movimientos.isEmpty())
        assertFalse(vm.buscandoUbicacion)
    }

    @Test fun laEsperaTerminaSinSenalYPermiteReintentar() = runTest(dispatcher) {
        var lecturas = 0
        val vm = mapa {
            if (++lecturas == 1) delay(30_000)
            PosicionMapa(ubicacion, testScheduler.currentTime)
        }
        vm.recenterOnUser()
        vm.recenterOnUser()
        advanceTimeBy(8_001)
        assertFalse(vm.buscandoUbicacion)
        assertTrue(vm.falloAlCentrar)
        assertTrue(movimientos.isEmpty())
        vm.recenterOnUser()
        runCurrent()
        assertFalse(vm.falloAlCentrar)
        assertEquals(listOf(ubicacion), movimientos)
    }

    @Test fun unaLecturaAnteriorNoDeshaceLaSeleccionDeHuanchaco() = runTest(dispatcher) {
        val vm = mapa {
            delay(1_000)
            PosicionMapa(ubicacion, testScheduler.currentTime)
        }
        vm.recenterOnUser()
        runCurrent()
        val playa = LatLng(-8.0825, -79.1197)
        vm.seleccionarLugarExterno("Huanchaco", playa.latitude, playa.longitude)
        advanceTimeBy(1_100)
        assertEquals("Huanchaco", vm.destinoSeleccionado?.label)
        assertEquals(listOf(playa), movimientos)
        assertFalse(vm.buscandoUbicacion)
    }

    @Test fun laPresentacionNoDuplicaLaEsperaDeUnaBusquedaLenta() {
        assertEquals(1_900L, esperaRestanteGuia(0))
        assertEquals(450L, esperaRestanteGuia(1_450))
        assertEquals(0L, esperaRestanteGuia(3_000))
    }

    @Test fun unDestinoCercanoSeEncuadraUnaSolaVezTrasMedirLaGuia() = runTest(dispatcher) {
        val vm = mapa { PosicionMapa(ubicacion, testScheduler.currentTime) }
        vm.recenterOnUser()
        runCurrent()
        movimientos.clear()
        vm.seleccionarLugarExterno("Cerca", -8.108, -79.027)
        runCurrent()
        assertTrue(movimientos.isEmpty())
        assertTrue(vm.caminataDirecta != null)
        val tick = vm.enfoqueItinerarioTick
        vm.encuadrarGuia(tick, animar = true)
        assertEquals(vm.caminataDirecta!!.coordenadas, movimientos)
        vm.encuadrarGuia(tick, animar = true)
        assertEquals(vm.caminataDirecta!!.coordenadas, movimientos)
    }

    @Test fun arrastrarDuranteLaPresentacionConservaLaCamaraManual() = runTest(dispatcher) {
        val vm = mapa { PosicionMapa(ubicacion, testScheduler.currentTime) }
        vm.recenterOnUser()
        runCurrent()
        movimientos.clear()
        vm.seleccionarLugarExterno("Cerca", -8.108, -79.027)
        runCurrent()
        vm.interrumpirRecorridoAutomatico()
        assertFalse(vm.encuadrarGuia(vm.enfoqueItinerarioTick, animar = true))
        assertTrue(movimientos.isEmpty())
    }
}
