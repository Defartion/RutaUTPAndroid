package com.example.rutautpnative.data.tracking

import android.content.Context
import com.example.rutautpnative.data.conexion.ConexionInstalacionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Un canal para el mapa, los detalles de ruta y las hojas de avisos. */
object RouteChangesStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _servicio = MutableStateFlow<RouteChangesService?>(null)
    val servicio = _servicio.asStateFlow()
    private val _alertas = MutableStateFlow<List<RouteChangesService.AlertaCambio>>(emptyList())
    val alertas = _alertas.asStateFlow()
    private var observador: Job? = null
    private var revision = -1

    fun iniciar(context: Context) {
        if (_servicio.value != null && revision == ConexionInstalacionStore.revision) return
        detener()
        revision = ConexionInstalacionStore.revision
        val config = MQTTConfiguration.paraReportes() ?: return
        val canal = RouteChangesService(config, context.applicationContext)
        _servicio.value = canal
        observador = scope.launch { canal.alertas.collect { _alertas.value = it } }
        canal.start()
    }

    fun detener() {
        observador?.cancel()
        observador = null
        _servicio.value?.stop()
        _servicio.value = null
        _alertas.value = emptyList()
    }
}
