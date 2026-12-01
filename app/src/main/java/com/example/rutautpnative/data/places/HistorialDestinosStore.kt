package com.example.rutautpnative.data.places

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DestinoReciente(val nombre: String, val detalle: String, val lat: Double, val lon: Double)

object HistorialDestinosStore {
    private const val KEY = "mapa.historial.destinos.v1"
    private var prefs: SharedPreferences? = null
    private val _historial = MutableStateFlow<List<DestinoReciente>>(emptyList())
    val historial = _historial.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.getSharedPreferences("rutautp.persistencia", Context.MODE_PRIVATE)
        val raw = prefs?.getString(KEY, null) ?: return
        _historial.value = runCatching { Json.decodeFromString<List<DestinoReciente>>(raw) }.getOrDefault(emptyList())
            .filter { it.nombre.isNotBlank() && it.lat in -90.0..90.0 && it.lon in -180.0..180.0 }.take(20)
    }

    fun guardar(destino: DestinoReciente) {
        if (destino.nombre.isBlank() || destino.lat !in -90.0..90.0 || destino.lon !in -180.0..180.0) return
        actualizar((listOf(destino) + historial.value.filterNot {
            it.nombre == destino.nombre && it.lat == destino.lat && it.lon == destino.lon
        }).take(20))
    }

    fun borrar() = actualizar(emptyList())

    private fun actualizar(lista: List<DestinoReciente>) {
        prefs?.edit()?.putString(KEY, Json.encodeToString(lista))?.apply()
        _historial.value = lista
    }
}
