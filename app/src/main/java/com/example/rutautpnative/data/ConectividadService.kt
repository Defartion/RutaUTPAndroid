package com.example.rutautpnative.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Estado efectivo de búsqueda y cálculo de caminatas, compartido por la app. */
object ConectividadService {
    enum class Estado { COMPROBANDO, CONECTADO, SIN_CONEXION }

    private const val KEY = "conectividad.modo.offline.v1"
    private var contexto: Context? = null
    private val _estado = MutableStateFlow(Estado.COMPROBANDO)
    val estado = _estado.asStateFlow()
    private val _manual = MutableStateFlow(false)
    val manual = _manual.asStateFlow()
    val soloDatosLocales: Boolean get() = manual.value || estado.value == Estado.SIN_CONEXION

    fun init(context: Context) {
        if (contexto != null) return
        contexto = context.applicationContext
        _manual.value = context.getSharedPreferences("rutautp.conectividad", Context.MODE_PRIVATE).getBoolean(KEY, false)
        val manager = context.getSystemService(ConnectivityManager::class.java)
        fun actualizar() {
            val caps = manager.getNetworkCapabilities(manager.activeNetwork)
            _estado.value = if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) {
                Estado.CONECTADO
            } else Estado.SIN_CONEXION
        }
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = actualizar()
            override fun onLost(network: Network) = actualizar()
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = actualizar()
        })
        actualizar()
    }

    fun establecerManual(activo: Boolean) {
        contexto?.getSharedPreferences("rutautp.conectividad", Context.MODE_PRIVATE)?.edit()?.putBoolean(KEY, activo)?.apply()
        _manual.value = activo
    }
}
