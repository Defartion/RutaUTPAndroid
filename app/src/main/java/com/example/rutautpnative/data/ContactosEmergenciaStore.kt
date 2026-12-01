package com.example.rutautpnative.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import com.example.rutautpnative.ui.idioma.L

//----Hasta 3 contactos de emergencia (ContactoEmergencia de iOS beacb63)----
// El primero conserva las claves históricas y vive en PreferenciasPerfilStore;
// los demás añaden «_2» y «_3» en el mismo archivo de preferencias. Las
// ranuras se mantienen contiguas: quitar uno sube los siguientes.
object ContactosEmergenciaStore {
    const val MAXIMO = 3
    private const val PREFS = "rutautp.persistencia"
    private val camposBase = listOf("emergencia_nombre", "emergencia_parentesco", "emergencia_numero", "emergencia_numeroAlternativo")

    /** Clave de un campo para la ranura indicada (0 = contacto principal). */
    fun clave(base: String, ranura: Int): String = if (ranura == 0) base else base + "_${ranura + 1}"

    /** Claves de los contactos 2 y 3; también figuran en el catálogo del respaldo. */
    val clavesAdicionales: List<String> = (1 until MAXIMO).flatMap { ranura -> camposBase.map { clave(it, ranura) } }

    data class Campos(val nombre: String = "", val parentesco: String = "", val numero: String = "", val alternativo: String = "")

    private var appContext: Context? = null
    // Espejo reactivo de las ranuras 1 y 2: la UI se redibuja al editarlas.
    private val adicionales = mutableStateListOf(*Array(MAXIMO - 1) { Campos() })

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for (ranura in 1 until MAXIMO) {
            fun leer(base: String) = prefs.getString(clave(base, ranura), "") ?: ""
            adicionales[ranura - 1] = Campos(leer(camposBase[0]), leer(camposBase[1]), leer(camposBase[2]), leer(camposBase[3]))
        }
    }

    fun campos(ranura: Int): Campos = if (ranura == 0) with(PreferenciasPerfilStore) {
        Campos(emergenciaNombre, emergenciaParentesco, emergenciaNumero, emergenciaAlternativo)
    } else adicionales.getOrNull(ranura - 1) ?: Campos()

    fun guardar(ranura: Int, campos: Campos) {
        if (ranura !in 0 until MAXIMO) return
        if (ranura == 0) {
            PreferenciasPerfilStore.establecerEmergencia(campos.nombre, campos.parentesco, campos.numero, campos.alternativo)
            return
        }
        adicionales[ranura - 1] = campos
        val valores = listOf(campos.nombre, campos.parentesco, campos.numero, campos.alternativo)
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.apply {
            camposBase.forEachIndexed { i, base ->
                // Una ranura vacía no deja claves: así no cuenta como ocupada.
                if (campos == Campos()) remove(clave(base, ranura)) else putString(clave(base, ranura), valores[i])
            }
            apply()
        }
    }

    /** Una ranura cuenta como ocupada si tiene nombre o teléfono. */
    fun ocupada(ranura: Int): Boolean = campos(ranura).let { it.nombre.isNotBlank() || it.numero.isNotBlank() }

    /** La siguiente libre es la primera vacía; null con los 3 guardados. */
    fun siguienteRanuraLibre(): Int? = (0 until MAXIMO).firstOrNull { !ocupada(it) }

    /** Quita un contacto y sube los siguientes para no dejar huecos. */
    fun quitar(ranura: Int) {
        if (ranura !in 0 until MAXIMO) return
        for (destino in ranura until MAXIMO) {
            guardar(destino, if (destino + 1 < MAXIMO) campos(destino + 1) else Campos())
        }
    }

    fun guardado(ranura: Int): ContactoEmergenciaGuardado? {
        val c = campos(ranura)
        val nombre = c.nombre.trim()
        val numero = c.numero.trim()
        if (nombre.isEmpty() && numero.isEmpty()) return null
        val principal = ContactoEmergencia.telefonoValido(c.numero)
        val otro = ContactoEmergencia.telefonoValido(c.alternativo)
        return ContactoEmergenciaGuardado(ranura, nombre, c.parentesco, numero, principal, otro.takeIf { it != principal })
    }

    /** Los contactos guardados, en orden. */
    val lista: List<ContactoEmergenciaGuardado> get() = (0 until MAXIMO).mapNotNull { guardado(it) }

    /** Los que se pueden llamar ahora mismo. */
    val llamables: List<ContactoEmergenciaGuardado> get() = lista.filter { it.numero != null }
}

data class ContactoEmergenciaGuardado(
    val ranura: Int,
    val nombre: String,
    val parentesco: String,
    /** Texto tal como se guardó, aunque no sea un número válido. */
    val numeroGuardado: String,
    /** Número listo para llamar, o null si no es válido. */
    val numero: String?,
    val alternativo: String?
) {
    val nombreVisible: String get() = nombre.ifEmpty { L.t("Mi contacto", "My contact") }
    val relacion: String? get() = Parentesco.desdeClave(parentesco)
}
