package com.example.rutautpnative.data.tracking

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

object MapVehiclePreferences {
    /** 0 es «Todos», como MapVehicleLimit.all de iOS. */
    const val TODOS = 0
    val opciones = listOf(TODOS, 5, 10, 15, 20, 25)
    /** Límite mientras el usuario no elija otro: «Todos» llenaba el mapa de
     *  micros en una instalación nueva (8d3985e de iOS). */
    const val PREDETERMINADO = 10
    private var context: Context? = null
    var limite by mutableIntStateOf(PREDETERMINADO)
        private set
    fun init(value: Context) {
        context = value.applicationContext
        limite = leer(value.getSharedPreferences("rutautp.persistencia", Context.MODE_PRIVATE))
    }

    /** Quien ya guardó un valor lo conserva. Un valor ilegible muestra todos
     *  los micros y no se reescribe. */
    internal fun leer(prefs: android.content.SharedPreferences): Int {
        if (!prefs.contains("mapa.micros-visibles.v1")) return PREDETERMINADO
        return runCatching { prefs.getInt("mapa.micros-visibles.v1", TODOS) }.getOrNull()?.takeIf { it in opciones } ?: TODOS
    }

    fun titulo(limite: Int): String =
        if (limite == TODOS) com.example.rutautpnative.ui.idioma.L.t("Todos", "All") else limite.toString()
    fun establecer(value: Int) {
        if (value !in opciones) return
        limite = value
        context?.getSharedPreferences("rutautp.persistencia", Context.MODE_PRIVATE)?.edit()?.putInt("mapa.micros-visibles.v1", value)?.apply()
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
