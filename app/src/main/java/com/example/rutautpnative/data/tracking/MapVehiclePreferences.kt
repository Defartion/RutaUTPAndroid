package com.example.rutautpnative.data.tracking

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

object MapVehiclePreferences {
    private const val CLAVE_LIMITE = "mapa.micros-visibles.v1"
    private const val LIMITE_PREDETERMINADO = 10
    private const val LIMITE_ANTERIOR = 25

    val opciones = listOf(5, 10, 15, 20, 25)
    private var context: Context? = null
    var limite by mutableIntStateOf(LIMITE_PREDETERMINADO)
        private set
    fun init(value: Context) {
        context = value.applicationContext
        val preferencias = value.getSharedPreferences("rutautp.persistencia", Context.MODE_PRIVATE)
        limite = try {
            preferencias.getInt(CLAVE_LIMITE, LIMITE_PREDETERMINADO).takeIf { it in opciones } ?: LIMITE_ANTERIOR
        } catch (_: ClassCastException) {
            LIMITE_ANTERIOR
        }
    }
    fun establecer(value: Int) {
        if (value !in opciones) return
        limite = value
        context?.getSharedPreferences("rutautp.persistencia", Context.MODE_PRIVATE)?.edit()?.putInt(CLAVE_LIMITE, value)?.apply()
    }
    fun <T> visibles(vehicles: List<T>, selectedID: String?, id: (T) -> String): List<T> = limitar(vehicles, limite, selectedID, id)
    fun <T> limitar(vehicles: List<T>, limit: Int, selectedID: String?, id: (T) -> String): List<T> {
        if (limit <= 0 || vehicles.size <= limit) return vehicles
        val visible = vehicles.take(limit).toMutableList()
        val selected = vehicles.firstOrNull { id(it) == selectedID }
        if (selected != null && visible.none { id(it) == selectedID }) visible[visible.lastIndex] = selected
        return visible
    }
}
